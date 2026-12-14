package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.entity.Alert;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API Angular : frais, encaissements, remises, annulations, journal de caisse, paiements d'inscription en ligne. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webscolarite;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebScolariteTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EleveRepository eleves;
    @Autowired AlertRepository alertes;
    private final RequestPostProcessor admin = user("admin@gmail.com").roles("ADMIN");

    private MvcResult faire(MockHttpServletRequestBuilder r, String corps, RequestPostProcessor qui) throws Exception {
        if (corps != null) r = r.contentType(MediaType.APPLICATION_JSON).content(corps);
        return mvc.perform(r.with(qui).with(csrf())).andReturn();
    }

    private MvcResult faire(MockHttpServletRequestBuilder r, String corps) throws Exception {
        return faire(r, corps, admin);
    }

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void fraisEncaissementsEtJournal() throws Exception {
        LocalDate passee = LocalDate.now().minusDays(10), future = LocalDate.now().plusMonths(2);
        // Saisie refusée : type absent, tranche négative
        assertThat(faire(post("/web-api/direction/scolarite/frais"), "{\"libelle\":\"Scolarité\",\"tranches\":[]}").getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(faire(post("/web-api/direction/scolarite/frais"), "{\"libelle\":\"Scolarité\",\"type\":\"SCOLARITE\",\"obligatoire\":true,"
                + "\"tranches\":[{\"montant\":-5,\"dateLimite\":\"" + future + "\"}]}")).get("message").asText()).contains("négatif");

        JsonNode f = lire(faire(post("/web-api/direction/scolarite/frais"), "{\"libelle\":\"Scolarité test\",\"type\":\"SCOLARITE\",\"obligatoire\":true,"
                + "\"tranches\":[{\"libelle\":\"1re tranche\",\"montant\":40000,\"dateLimite\":\"" + passee + "\"},"
                + "{\"libelle\":\"2e tranche\",\"montant\":60000,\"dateLimite\":\"" + future + "\"}]}"));
        long fraisId = f.get("id").asLong();
        assertThat(f.get("montant").asLong()).isEqualTo(100000);
        assertThat(lire(faire(get("/web-api/direction/scolarite/frais"), null)).get("frais").findValues("id").stream().map(JsonNode::asLong)).contains(fraisId);

        // Un élève inscrit doit 100 000, dont 40 000 échus
        long eleveId = eleves.findAll().stream().filter(e -> e.getClasse() != null).findFirst().orElseThrow().getId();
        JsonNode fiche = lire(faire(get("/web-api/direction/scolarite/eleves/" + eleveId), null));
        assertThat(fiche.get("situation").get("du").asLong()).isEqualTo(100000);
        assertThat(fiche.get("situation").get("enRetard").asLong()).isEqualTo(40000);
        JsonNode accueil = lire(faire(get("/web-api/direction/scolarite").param("filtre", "retard"), null));
        assertThat(accueil.get("situations").findValues("eleveId").stream().map(JsonNode::asLong)).contains(eleveId);

        // Encaissement : référence obligatoire hors espèces, paiement en ligne refusé ici
        assertThat(lire(faire(post("/web-api/direction/scolarite/eleves/" + eleveId + "/encaisser"), "{\"montant\":40000,\"mode\":\"MOBILE_MONEY\"}"))
                .get("message").asText()).contains("référence");
        assertThat(faire(post("/web-api/direction/scolarite/eleves/" + eleveId + "/encaisser"), "{\"montant\":40000,\"mode\":\"BANQUE_EN_LIGNE\",\"reference\":\"X\"}")
                .getResponse().getStatus()).isEqualTo(400);
        JsonNode p = lire(faire(post("/web-api/direction/scolarite/eleves/" + eleveId + "/encaisser"), "{\"montant\":40000,\"mode\":\"ESPECES\",\"payeur\":\"Tante\"}"));
        assertThat(p.get("numero").asText()).startsWith("R");
        assertThat(lire(faire(get("/web-api/direction/scolarite/eleves/" + eleveId), null)).get("situation").get("enRetard").asLong()).isZero();

        // Remise de 10 000 : reste 50 000
        JsonNode s = lire(faire(put("/web-api/direction/scolarite/eleves/" + eleveId + "/ajustements/" + fraisId), "{\"remise\":10000,\"motif\":\"Bourse\"}"));
        assertThat(s.get("reste").asLong()).isEqualTo(50000);
        assertThat(faire(put("/web-api/direction/scolarite/eleves/" + eleveId + "/ajustements/" + fraisId), "{\"remise\":200000}").getResponse().getStatus()).isEqualTo(400);

        // Journal de caisse, puis annulation (motif obligatoire, pas deux fois)
        JsonNode j = lire(faire(get("/web-api/direction/scolarite/journal").param("du", LocalDate.now().toString()).param("au", LocalDate.now().toString()), null));
        assertThat(j.get("total").asLong()).isGreaterThanOrEqualTo(40000);
        long pid = p.get("id").asLong();
        assertThat(faire(post("/web-api/direction/scolarite/paiements/" + pid + "/annuler"), "{\"motif\":\" \"}").getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(faire(post("/web-api/direction/scolarite/paiements/" + pid + "/annuler"), "{\"motif\":\"Erreur de saisie\"}")).get("annule").asBoolean()).isTrue();
        assertThat(faire(post("/web-api/direction/scolarite/paiements/" + pid + "/annuler"), "{\"motif\":\"Encore\"}").getResponse().getStatus()).isEqualTo(400);

        // Les actions sont inscrites au journal des actions
        JsonNode ja = lire(faire(get("/web-api/direction/journal").param("domaine", "FINANCES"), null));
        assertThat(ja.toString()).contains("Encaissement").contains("Annulation d'un paiement").contains("Remise ou souscription");

        assertThat(faire(delete("/web-api/direction/scolarite/frais/" + fraisId), null).getResponse().getStatus()).isIn(200, 400, 409);
    }

    @Test
    void paiementsDInscriptionEtDroits() throws Exception {
        long eleveId = eleves.findAll().stream().filter(e -> e.getClasse() != null).reduce((x, y) -> y).orElseThrow().getId();
        Alert a = alertes.save(Alert.builder().type(AlertType.TUITION_PAYMENT).status(AlertStatus.PENDING).studentId(eleveId)
                .amount(25000.0).currency("XOF").transactionId("tx-web-1").message("Paiement d'inscription").createdAt(OffsetDateTime.now()).build());

        JsonNode l = lire(faire(get("/web-api/direction/inscriptions"), null));
        assertThat(l.get("aValider").findValues("id").stream().map(JsonNode::asLong)).contains(a.getId());
        assertThat(faire(post("/web-api/direction/inscriptions/" + a.getId() + "/confirmer"), null).getResponse().getStatus()).isEqualTo(200);
        // Une alerte déjà traitée ne peut plus être rejetée (le reçu existe déjà)
        assertThat(lire(faire(post("/web-api/direction/inscriptions/" + a.getId() + "/rejeter"), null)).get("message").asText()).contains("déjà été confirmé");
        assertThat(lire(faire(get("/web-api/direction/inscriptions"), null)).get("payes").findValues("id").stream().map(JsonNode::asLong)).contains(eleveId);

        // Droits : le module Élèves ne donne pas accès à la caisse, et inversement
        var eleves = user("secretariat@etab.ci").authorities(() -> "MODULE_ELEVES");
        var finances = user("comptable@etab.ci").authorities(() -> "MODULE_FINANCES");
        assertThat(faire(get("/web-api/direction/scolarite"), null, eleves).getResponse().getStatus()).isEqualTo(403);
        assertThat(faire(get("/web-api/direction/inscriptions"), null, eleves).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(get("/web-api/direction/scolarite/frais"), null, finances).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(get("/web-api/direction/inscriptions"), null, finances).getResponse().getStatus()).isEqualTo(403);
    }
}
