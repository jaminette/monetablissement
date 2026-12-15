package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeFrais;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.PaiementRepository;
import mon_etab.ci.projet_mon_etab_v11.service.PaiementEnLigneService;
import mon_etab.ci.projet_mon_etab_v11.service.PaydunyaService;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Paiement en ligne de la scolarité par PayDunya : création, retour, notification, une seule écriture par paiement. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:paydunya;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaydunyaTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EleveRepository eleves;
    @Autowired PaiementRepository paiements;
    @Autowired ScolariteService scolarite;
    @MockitoBean PaydunyaService paydunya;
    private final RequestPostProcessor parent = user("parent@etab.ci").roles("PARENT");

    private MvcResult envoyer(MockHttpServletRequestBuilder r, Object corps) throws Exception {
        return mvc.perform(r.with(parent).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corps))).andReturn();
    }

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private PaydunyaService.Facture facture(String token, String statut, long montant, String reference, String canal, long parentId, long eleveId, Long fraisId) {
        Map<String, Object> d = new HashMap<>(Map.of("reference", reference, "parentId", parentId, "eleveId", eleveId, "montant", montant, "canal", canal));
        if (fraisId != null) d.put("fraisId", fraisId);
        return new PaydunyaService.Facture(token, statut, montant, json.valueToTree(d));
    }

    @Test
    void parcoursDePaiement() throws Exception {
        var enfant = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        var autre = eleves.findByEmail("sophie@etab.ci").orElseThrow();
        long parentId = enfant.getParent().getId();
        var frais = scolarite.enregistrerFrais(null, "Scolarité test", TypeFrais.SCOLARITE, enfant.getClasse().getId(), true,
                List.of(new ScolariteService.Tranche("1re tranche", 60000, LocalDate.now().plusDays(10)),
                        new ScolariteService.Tranche("2e tranche", 40000, LocalDate.now().plusDays(60))));
        long reste = scolarite.situation(enfant.getId()).reste();
        assertThat(reste).isGreaterThanOrEqualTo(100000);

        // Sans clés : indisponible
        when(paydunya.configure()).thenReturn(false);
        assertThat(lire(mvc.perform(get("/web-api/parent/paiements/disponible").with(parent)).andReturn()).get("actif").asBoolean()).isFalse();

        when(paydunya.configure()).thenReturn(true);
        when(paydunya.creerFacture(anyLong(), anyString(), anyString(), anyMap(), anyString(), anyString(), anyString(), anyMap()))
                .thenReturn("https://paydunya.com/sandbox-checkout/invoice/test_abc");
        JsonNode dispo = lire(mvc.perform(get("/web-api/parent/paiements/disponible").with(parent)).andReturn());
        assertThat(dispo.get("actif").asBoolean()).isTrue();
        assertThat(dispo.get("moyens").findValuesAsText("code")).contains("wave-ci", "orange-money-ci", "card");

        // Contrôles avant d'envoyer vers PayDunya
        String url = "/web-api/parent/paiements/paydunya";
        assertThat(envoyer(post(url), Map.of("enfantId", autre.getId(), "montant", 1000, "canal", "wave-ci")).getResponse().getStatus()).isEqualTo(403);
        assertThat(envoyer(post(url), Map.of("enfantId", enfant.getId(), "montant", 0, "canal", "wave-ci")).getResponse().getStatus()).isEqualTo(400);
        assertThat(envoyer(post(url), Map.of("enfantId", enfant.getId(), "montant", 1000, "canal", "bitcoin")).getResponse().getStatus()).isEqualTo(400);
        assertThat(envoyer(post(url), Map.of("enfantId", enfant.getId(), "fraisId", frais.getId(), "montant", 100001, "canal", "wave-ci"))
                .getResponse().getStatus()).isEqualTo(400);
        MvcResult r = envoyer(post(url), Map.of("enfantId", enfant.getId(), "fraisId", frais.getId(), "montant", 60000, "canal", "orange-money-ci"));
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(200);
        assertThat(lire(r).get("url").asText()).isEqualTo("https://paydunya.com/sandbox-checkout/invoice/test_abc");
        verify(paydunya).creerFacture(eq(60000L), contains("Scolarité test"), eq("orange-money-ci"), anyMap(), anyString(),
                endsWith("/app/parent/scolarite"), endsWith("/api/paydunya/notification"),
                argThat(m -> m.get("reference").toString().startsWith("MT-") && m.get("eleveId").equals(enfant.getId())));

        String verifier = "/web-api/parent/paiements/paydunya/verifier";
        // Retour : paiement annulé → rien n'est enregistré
        when(paydunya.confirmer("test_annule")).thenReturn(facture("test_annule", "cancelled", 60000, "MT-ANNULE", "wave-ci", parentId, enfant.getId(), frais.getId()));
        JsonNode b = lire(envoyer(post(verifier), Map.of("token", "test_annule")));
        assertThat(b.get("paye").asBoolean()).isFalse();
        assertThat(b.get("message").asText()).contains("annulé");
        assertThat(paiements.findFirstByReference("MT-ANNULE")).isEmpty();

        // Retour : paiement Orange Money réussi → enregistré en Mobile Money, une seule fois
        when(paydunya.confirmer("test_ok1")).thenReturn(facture("test_ok1", "completed", 60000, "MT-OK1", "orange-money-ci", parentId, enfant.getId(), frais.getId()));
        b = lire(envoyer(post(verifier), Map.of("token", "test_ok1")));
        assertThat(b.get("paye").asBoolean()).isTrue();
        assertThat(b.get("numero").asText()).isNotBlank();
        var p = paiements.findFirstByReference("MT-OK1").orElseThrow();
        assertThat(p.getMode()).isEqualTo(ModePaiement.MOBILE_MONEY);
        assertThat(p.getMontant()).isEqualTo(60000);
        assertThat(p.getFrais().getId()).isEqualTo(frais.getId());
        assertThat(p.getPayeur()).contains("PayDunya, Orange Money");
        envoyer(post(verifier), Map.of("token", "test_ok1"));
        assertThat(paiements.findAll().stream().filter(x -> "MT-OK1".equals(x.getReference())).count()).isEqualTo(1);
        assertThat(scolarite.situation(enfant.getId()).reste()).isEqualTo(reste - 60000);

        // Montant payé différent du montant demandé : refusé
        when(paydunya.confirmer("test_triche")).thenReturn(new PaydunyaService.Facture("test_triche", "completed", 100,
                json.valueToTree(Map.of("reference", "MT-TRICHE", "parentId", parentId, "eleveId", enfant.getId(), "montant", 5000, "canal", "card"))));
        assertThat(lire(envoyer(post(verifier), Map.of("token", "test_triche"))).get("paye").asBoolean()).isFalse();
        assertThat(paiements.findFirstByReference("MT-TRICHE")).isEmpty();

        // Une facture d'un autre parent est refusée ; un token mal formé aussi
        when(paydunya.confirmer("test_autre")).thenReturn(facture("test_autre", "completed", 1000, "MT-AUTRE", "card", parentId + 999, autre.getId(), null));
        assertThat(envoyer(post(verifier), Map.of("token", "test_autre")).getResponse().getStatus()).isEqualTo(403);
        assertThat(envoyer(post(verifier), Map.of("token", "../x")).getResponse().getStatus()).isEqualTo(400);

        // Notification de PayDunya (le parent a fermé la page) : carte → « Paiement en ligne »
        when(paydunya.confirmer("test_notif")).thenReturn(facture("test_notif", "completed", 15000, "MT-NOTIF", "card", parentId, enfant.getId(), null));
        when(paydunya.empreinteValide("fausse")).thenReturn(false);
        when(paydunya.empreinteValide("bonne")).thenReturn(true);
        assertThat(mvc.perform(post("/api/paydunya/notification").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("data[invoice][token]", "test_notif").param("data[hash]", "fausse")).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(paiements.findFirstByReference("MT-NOTIF")).isEmpty();
        assertThat(mvc.perform(post("/api/paydunya/notification").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("data[invoice][token]", "test_notif").param("data[hash]", "bonne")).andReturn().getResponse().getStatus()).isEqualTo(200);
        var w = paiements.findFirstByReference("MT-NOTIF").orElseThrow();
        assertThat(w.getMode()).isEqualTo(ModePaiement.BANQUE_EN_LIGNE);
        assertThat(w.getPayeur()).contains("carte bancaire");
        // Le retour du parent après la notification ne crée pas de doublon
        b = lire(envoyer(post(verifier), Map.of("token", "test_notif")));
        assertThat(b.get("paiementId").asLong()).isEqualTo(w.getId());
        assertThat(paiements.findAll().stream().filter(x -> "MT-NOTIF".equals(x.getReference())).count()).isEqualTo(1);

        // Réservé aux parents
        assertThat(mvc.perform(post(url).with(user("eleve@etab.ci").roles("STUDENT")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void modesEtEmpreinte() throws Exception {
        assertThat(PaiementEnLigneService.mode("wave-ci")).isEqualTo(ModePaiement.MOBILE_MONEY);
        assertThat(PaiementEnLigneService.mode("mtn-ci")).isEqualTo(ModePaiement.MOBILE_MONEY);
        assertThat(PaiementEnLigneService.mode("card")).isEqualTo(ModePaiement.BANQUE_EN_LIGNE);
        assertThat(PaiementEnLigneService.tokenValide("test_AbC-123")).isTrue();
        assertThat(PaiementEnLigneService.tokenValide("a/b")).isFalse();

        PaydunyaService vrai = new PaydunyaService("cle-principale", "cle-privee", "jeton", "test", "http://localhost:1", json);
        String empreinte = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest("cle-principale".getBytes(StandardCharsets.UTF_8)));
        assertThat(vrai.configure()).isTrue();
        assertThat(vrai.production()).isFalse();
        assertThat(vrai.empreinteValide(empreinte)).isTrue();
        assertThat(vrai.empreinteValide(empreinte.toUpperCase())).isTrue();
        assertThat(vrai.empreinteValide(empreinte.replace('a', 'b'))).isFalse();
        assertThat(vrai.empreinteValide(null)).isFalse();
        assertThat(new PaydunyaService("", "cle-privee", "jeton", "test", "http://localhost:1", json).empreinteValide(empreinte)).isFalse();
        // Refus de PayDunya traduits pour le parent
        assertThat(PaydunyaService.traduire("This account has been blocked. Please contact PayDunya support.")).contains("caisse");
        assertThat(PaydunyaService.traduire("L'API sandbox est désactivée.")).contains("mode test");
        assertThat(PaydunyaService.traduire("Montant trop faible.")).isEqualTo("PayDunya a refusé la demande : Montant trop faible.");
        // Réponse de confirmation : montant en FCFA, données personnalisées relues
        var f = vrai.lire("test_x", json.readTree("{\"status\":\"completed\",\"invoice\":{\"total_amount\":\"15000\"},\"custom_data\":{\"reference\":\"MT-1\"}}"));
        assertThat(f.payee()).isTrue();
        assertThat(f.montant()).isEqualTo(15000);
        assertThat(f.donnees().path("reference").asText()).isEqualTo("MT-1");
    }
}
