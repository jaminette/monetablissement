package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API Angular : discipline, cahiers de textes, conseils de classe, vacations, personnel et accès. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webviescolaire;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebVieScolaireTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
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

    private int statut(MockHttpServletRequestBuilder r, String module) throws Exception {
        return faire(r, null, user("x@etab.ci").authorities(() -> module)).getResponse().getStatus();
    }

    @Test
    void disciplineCahierEtConseil() throws Exception {
        JsonNode d = lire(faire(get("/web-api/direction/discipline"), null));
        assertThat(d.get("natures").size()).isPositive();
        long eleveId = d.get("eleves").get(0).get("id").asLong();
        int avant = d.get("aTraiter").size();

        // Signalement : faits obligatoires, pas de date future
        assertThat(lire(faire(post("/web-api/direction/discipline"), "{\"eleveId\":" + eleveId + ",\"nature\":\"INSOLENCE\",\"description\":\" \"}"))
                .get("message").asText()).contains("Décrivez");
        assertThat(faire(post("/web-api/direction/discipline"), "{\"eleveId\":" + eleveId + ",\"nature\":\"INSOLENCE\",\"description\":\"Insolent\",\"date\":\""
                + LocalDate.now().plusDays(2) + "\"}").getResponse().getStatus()).isEqualTo(400);
        JsonNode i = lire(faire(post("/web-api/direction/discipline"), "{\"eleveId\":" + eleveId + ",\"nature\":\"INSOLENCE\",\"description\":\"A répondu au professeur\"}"));
        assertThat(i.get("traite").asBoolean()).isFalse();
        assertThat(lire(faire(get("/web-api/direction/discipline"), null)).get("aTraiter").size()).isEqualTo(avant + 1);

        // Décision, puis refus d'une seconde décision
        long id = i.get("id").asLong();
        assertThat(faire(post("/web-api/direction/discipline/" + id + "/traiter"), "{\"sanction\":\"INCONNUE\"}").getResponse().getStatus()).isEqualTo(400);
        JsonNode t = lire(faire(post("/web-api/direction/discipline/" + id + "/traiter"), "{\"sanction\":\"CONSIGNE\",\"detail\":\"2 heures\"}"));
        assertThat(t.get("traite").asBoolean()).isTrue();
        assertThat(t.get("detailSanction").asText()).isEqualTo("2 heures");
        assertThat(lire(faire(post("/web-api/direction/discipline/" + id + "/traiter"), "{\"sanction\":\"BLAME\"}")).get("message").asText()).contains("déjà");
        assertThat(lire(faire(get("/web-api/direction/discipline"), null)).get("recents").toString()).contains("A répondu au professeur");

        // Cahier de textes : semaine ramenée au lundi
        JsonNode c = lire(faire(get("/web-api/direction/cahier").param("semaine", "2026-12-17"), null));
        assertThat(c.get("lundi").asText()).isEqualTo("2026-12-14");
        assertThat(c.get("classeId").isNull()).isFalse();

        // Conseil de classe : une distinction par élève, période contrôlée
        JsonNode k = lire(faire(get("/web-api/direction/conseil"), null));
        long classeId = k.get("classeId").asLong();
        assertThat(faire(get("/web-api/direction/conseil").param("periode", "9"), null).getResponse().getStatus()).isEqualTo(400);
        if (k.get("lignes").size() > 0) {
            long e = k.get("lignes").get(0).get("eleveId").asLong();
            JsonNode r = lire(faire(put("/web-api/direction/conseil").param("classeId", "" + classeId).param("periode", "1"),
                    "[{\"eleveId\":" + e + ",\"distinction\":\"FELICITATIONS\",\"appreciation\":\"Excellent trimestre\"}]"));
            assertThat(r.get("enregistres").asInt()).isEqualTo(1);
            JsonNode l = r.get("conseil").get("lignes");
            for (JsonNode x : l) {
                if (x.get("eleveId").asLong() == e) {
                    assertThat(x.get("distinction").asText()).isEqualTo("FELICITATIONS");
                    assertThat(x.get("appreciation").asText()).isEqualTo("Excellent trimestre");
                    assertThat(x.get("enregistree").asBoolean()).isTrue();
                }
            }
            assertThat(faire(put("/web-api/direction/conseil").param("classeId", "" + classeId).param("periode", "1"),
                    "[{\"eleveId\":" + e + ",\"distinction\":\"MEDAILLE\"}]").getResponse().getStatus()).isEqualTo(400);
        }

        JsonNode j = lire(faire(get("/web-api/direction/journal").param("domaine", "VIE_SCOLAIRE"), null));
        assertThat(j.toString()).contains("Incident signalé").contains("Décision disciplinaire");

        // Droits : vie scolaire pour la discipline et le cahier, pédagogie pour le conseil
        assertThat(statut(get("/web-api/direction/discipline"), "MODULE_VIE_SCOLAIRE")).isEqualTo(200);
        assertThat(statut(get("/web-api/direction/cahier"), "MODULE_FINANCES")).isEqualTo(403);
        assertThat(statut(get("/web-api/direction/conseil"), "MODULE_PEDAGOGIE")).isEqualTo(200);
        assertThat(statut(get("/web-api/direction/conseil"), "MODULE_VIE_SCOLAIRE")).isEqualTo(403);
    }

    @Test
    void vacationsEtPersonnel() throws Exception {
        String mois = YearMonth.now().toString();
        JsonNode v = lire(faire(get("/web-api/direction/vacations").param("mois", mois), null));
        assertThat(faire(get("/web-api/direction/vacations").param("mois", "décembre"), null).getResponse().getStatus()).isEqualTo(400);
        long ens = v.get("enseignants").get(0).get("id").asLong();

        // Statut : taux obligatoire pour un vacataire
        assertThat(lire(faire(post("/web-api/direction/vacations/statut").param("mois", mois), "{\"enseignantId\":" + ens + ",\"vacataire\":true}"))
                .get("message").asText()).contains("taux");
        JsonNode s = lire(faire(post("/web-api/direction/vacations/statut").param("mois", mois), "{\"enseignantId\":" + ens + ",\"vacataire\":true,\"taux\":6000}"));
        assertThat(s.get("etats").toString()).contains("\"enseignantId\":" + ens);

        // Séances : durée contrôlée, ajout, retrait, validation puis paiement
        String url = "/web-api/direction/vacations/" + ens;
        assertThat(faire(post(url + "/seances"), "{\"date\":\"" + LocalDate.now() + "\",\"minutes\":5}").getResponse().getStatus()).isEqualTo(400);
        JsonNode a = lire(faire(post(url + "/seances"), "{\"date\":\"" + LocalDate.now() + "\",\"minutes\":90,\"libelle\":\"Rattrapage\"}"));
        JsonNode b = lire(faire(post(url + "/seances"), "{\"date\":\"" + LocalDate.now() + "\",\"minutes\":60,\"libelle\":\"Surveillance\"}"));
        assertThat(b.get("etat").get("montantAValider").asLong()).isGreaterThanOrEqualTo(15000);
        long retirer = -1;
        for (JsonNode x : b.get("lignes")) if ("Surveillance".equals(x.get("libelle").asText())) retirer = x.get("id").asLong();
        assertThat(retirer).isPositive();
        assertThat(a.get("lignes").toString()).contains("Rattrapage");
        assertThat(faire(delete(url + "/seances/" + retirer).param("mois", mois), null).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(delete(url + "/seances/" + retirer).param("mois", mois), null).getResponse().getStatus()).isEqualTo(404);
        JsonNode val = lire(faire(post(url + "/valider").param("mois", mois), null));
        assertThat(val.get("etat").get("minutesAValider").asInt()).isZero();
        assertThat(val.get("etat").get("montantValide").asLong()).isPositive();
        JsonNode p = lire(faire(post(url + "/payer").param("mois", mois), "{\"reference\":\"VIR-42\"}"));
        assertThat(p.get("etat").get("montantValide").asLong()).isZero();
        assertThat(p.get("etat").get("montantPaye").asLong()).isPositive();
        assertThat(lire(faire(post(url + "/payer").param("mois", mois), "{\"reference\":\"\"}")).get("message").asText()).contains("Aucune séance validée");

        // Personnel : création (mot de passe provisoire renvoyé une fois), accès, nouveau mot de passe
        JsonNode c = lire(faire(post("/web-api/direction/personnel"), "{\"prenom\":\"Awa\",\"nom\":\"Koné\",\"email\":\"Awa.Kone@etab.ci\",\"fonction\":\"ECONOME\",\"modules\":[\"FINANCES\"]}"));
        String mdp = c.get("motDePasse").asText();
        assertThat(mdp).hasSize(10);
        assertThat(c.get("email").asText()).isEqualTo("awa.kone@etab.ci");
        JsonNode membre = null;
        for (JsonNode x : c.get("page").get("personnels")) if (x.get("email").asText().equals("awa.kone@etab.ci")) membre = x;
        assertThat(membre).isNotNull();
        assertThat(membre.get("modules").toString()).isEqualTo("[\"FINANCES\"]");
        assertThat(faire(post("/web-api/direction/personnel"), "{\"prenom\":\"A\",\"nom\":\"B\",\"email\":\"awa.kone@etab.ci\",\"fonction\":\"AUTRE\"}").getResponse().getStatus()).isEqualTo(400);
        long pid = membre.get("id").asLong();
        JsonNode m = lire(faire(put("/web-api/direction/personnel/" + pid), "{\"fonction\":\"ECONOME\",\"modules\":[\"FINANCES\",\"PILOTAGE\"],\"actif\":false}"));
        for (JsonNode x : m.get("personnels")) if (x.get("id").asLong() == pid) {
            assertThat(x.get("actif").asBoolean()).isFalse();
            assertThat(x.get("modules").toString()).isEqualTo("[\"FINANCES\",\"PILOTAGE\"]");
        }
        String nouveau = lire(faire(post("/web-api/direction/personnel/" + pid + "/mot-de-passe"), null)).get("motDePasse").asText();
        assertThat(nouveau).hasSize(10).isNotEqualTo(mdp);

        JsonNode jc = lire(faire(get("/web-api/direction/journal").param("domaine", "COMPTES"), null));
        assertThat(jc.toString()).contains("Compte du personnel créé").contains("Mot de passe provisoire recréé").doesNotContain(mdp).doesNotContain(nouveau);
        assertThat(lire(faire(get("/web-api/direction/journal").param("domaine", "PERSONNEL"), null)).toString()).contains("Vacations payées").contains("VIR-42");

        // Droits : vacations pour le module personnel, comptes réservés au chef d'établissement
        assertThat(statut(get("/web-api/direction/vacations"), "MODULE_PERSONNEL")).isEqualTo(200);
        assertThat(statut(get("/web-api/direction/vacations"), "MODULE_FINANCES")).isEqualTo(403);
        assertThat(statut(get("/web-api/direction/personnel"), "MODULE_PERSONNEL")).isEqualTo(403);
    }
}
