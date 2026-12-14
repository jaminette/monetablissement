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
import mon_etab.ci.projet_mon_etab_v11.service.PaystackService;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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

/** Paiement en ligne de la scolarité par Paystack : création, retour, notification, une seule écriture par transaction. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:paystack;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaystackTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EleveRepository eleves;
    @Autowired PaiementRepository paiements;
    @Autowired ScolariteService scolarite;
    @MockitoBean PaystackService paystack;
    private final RequestPostProcessor parent = user("parent@etab.ci").roles("PARENT");

    private MvcResult envoyer(MockHttpServletRequestBuilder r, Object corps) throws Exception {
        return mvc.perform(r.with(parent).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corps))).andReturn();
    }

    private JsonNode transaction(String statut, long montant, String canal, long parentId, long eleveId, Long fraisId) {
        Map<String, Object> meta = new java.util.HashMap<>(Map.of("parentId", parentId, "eleveId", eleveId));
        if (fraisId != null) meta.put("fraisId", fraisId);
        return json.valueToTree(meta);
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

        // Sans clé : indisponible
        when(paystack.configure()).thenReturn(false);
        JsonNode dispo = json.readTree(mvc.perform(get("/web-api/parent/paiements/disponible").with(parent)).andReturn().getResponse().getContentAsString());
        assertThat(dispo.get("actif").asBoolean()).isFalse();

        when(paystack.configure()).thenReturn(true);
        when(paystack.devise()).thenReturn("XOF");
        when(paystack.initialiser(anyString(), anyLong(), anyString(), anyString(), anyMap())).thenReturn("https://checkout.paystack.com/abc");

        // Contrôles avant d'envoyer vers Paystack
        assertThat(envoyer(post("/web-api/parent/paiements/paystack"), Map.of("enfantId", autre.getId(), "montant", 1000)).getResponse().getStatus()).isEqualTo(403);
        assertThat(envoyer(post("/web-api/parent/paiements/paystack"), Map.of("enfantId", enfant.getId(), "montant", 0)).getResponse().getStatus()).isEqualTo(400);
        assertThat(envoyer(post("/web-api/parent/paiements/paystack"), Map.of("enfantId", enfant.getId(), "fraisId", frais.getId(), "montant", 100001))
                .getResponse().getStatus()).isEqualTo(400);
        MvcResult r = envoyer(post("/web-api/parent/paiements/paystack"), Map.of("enfantId", enfant.getId(), "fraisId", frais.getId(), "montant", 60000));
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(200);
        assertThat(json.readTree(r.getResponse().getContentAsString()).get("url").asText()).isEqualTo("https://checkout.paystack.com/abc");
        verify(paystack).initialiser(eq("parent@etab.ci"), eq(60000L), startsWith("MT-"), endsWith("/app/parent/scolarite"), anyMap());

        // Retour : paiement abandonné → rien n'est enregistré
        when(paystack.verifier("MT-ABANDON")).thenReturn(new PaystackService.Transaction("MT-ABANDON", "abandoned", 60000, "XOF", "card",
                transaction("abandoned", 60000, "card", parentId, enfant.getId(), frais.getId())));
        JsonNode b = json.readTree(envoyer(post("/web-api/parent/paiements/paystack/verifier"), Map.of("reference", "MT-ABANDON")).getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(b.get("paye").asBoolean()).isFalse();
        assertThat(paiements.findFirstByReference("MT-ABANDON")).isEmpty();

        // Retour : paiement Mobile Money réussi → enregistré avec le bon mode, une seule fois
        when(paystack.verifier("MT-OK1")).thenReturn(new PaystackService.Transaction("MT-OK1", "success", 60000, "XOF", "mobile_money",
                transaction("success", 60000, "mobile_money", parentId, enfant.getId(), frais.getId())));
        b = json.readTree(envoyer(post("/web-api/parent/paiements/paystack/verifier"), Map.of("reference", "MT-OK1")).getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(b.get("paye").asBoolean()).isTrue();
        assertThat(b.get("numero").asText()).isNotBlank();
        var p = paiements.findFirstByReference("MT-OK1").orElseThrow();
        assertThat(p.getMode()).isEqualTo(ModePaiement.MOBILE_MONEY);
        assertThat(p.getMontant()).isEqualTo(60000);
        assertThat(p.getFrais().getId()).isEqualTo(frais.getId());
        assertThat(p.getPayeur()).contains("Paystack, Mobile Money");
        envoyer(post("/web-api/parent/paiements/paystack/verifier"), Map.of("reference", "MT-OK1"));
        assertThat(paiements.findAll().stream().filter(x -> "MT-OK1".equals(x.getReference())).count()).isEqualTo(1);
        assertThat(scolarite.situation(enfant.getId()).reste()).isEqualTo(reste - 60000);

        // Une transaction d'un autre parent est refusée
        when(paystack.verifier("MT-AUTRE")).thenReturn(new PaystackService.Transaction("MT-AUTRE", "success", 1000, "XOF", "card",
                transaction("success", 1000, "card", parentId + 999, autre.getId(), null)));
        assertThat(envoyer(post("/web-api/parent/paiements/paystack/verifier"), Map.of("reference", "MT-AUTRE")).getResponse().getStatus()).isEqualTo(403);
        assertThat(envoyer(post("/web-api/parent/paiements/paystack/verifier"), Map.of("reference", "ABC")).getResponse().getStatus()).isEqualTo(400);

        // Notification de Paystack (le parent a fermé la page) : carte → « Paiement en ligne »
        when(paystack.verifier("MT-WEB")).thenReturn(new PaystackService.Transaction("MT-WEB", "success", 15000, "XOF", "card",
                transaction("success", 15000, "card", parentId, enfant.getId(), null)));
        byte[] corps = "{\"event\":\"charge.success\",\"data\":{\"reference\":\"MT-WEB\"}}".getBytes(StandardCharsets.UTF_8);
        when(paystack.lireJson(any())).thenAnswer(i -> json.readTree((byte[]) i.getArgument(0)));
        when(paystack.signatureValide(any(), eq("faux"))).thenReturn(false);
        when(paystack.signatureValide(any(), eq("bon"))).thenReturn(true);
        assertThat(mvc.perform(post("/api/paystack/webhook").header("x-paystack-signature", "faux").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(paiements.findFirstByReference("MT-WEB")).isEmpty();
        assertThat(mvc.perform(post("/api/paystack/webhook").header("x-paystack-signature", "bon").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        var w = paiements.findFirstByReference("MT-WEB").orElseThrow();
        assertThat(w.getMode()).isEqualTo(ModePaiement.BANQUE_EN_LIGNE);
        assertThat(w.getPayeur()).contains("carte bancaire");
        // Le retour du parent après la notification ne crée pas de doublon
        b = json.readTree(envoyer(post("/web-api/parent/paiements/paystack/verifier"), Map.of("reference", "MT-WEB")).getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(b.get("paiementId").asLong()).isEqualTo(w.getId());
        assertThat(paiements.findAll().stream().filter(x -> "MT-WEB".equals(x.getReference())).count()).isEqualTo(1);

        // Réservé aux parents
        assertThat(mvc.perform(post("/web-api/parent/paiements/paystack").with(user("eleve@etab.ci").roles("STUDENT")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void modesEtSignature() throws Exception {
        assertThat(PaiementEnLigneService.mode("mobile_money")).isEqualTo(ModePaiement.MOBILE_MONEY);
        assertThat(PaiementEnLigneService.mode("bank_transfer")).isEqualTo(ModePaiement.VIREMENT);
        assertThat(PaiementEnLigneService.mode("card")).isEqualTo(ModePaiement.BANQUE_EN_LIGNE);

        PaystackService vrai = new PaystackService("sk_test_cle", "http://localhost:1", "XOF", 100, json);
        byte[] corps = "{\"event\":\"charge.success\"}".getBytes(StandardCharsets.UTF_8);
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec("sk_test_cle".getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        String signature = HexFormat.of().formatHex(mac.doFinal(corps));
        assertThat(vrai.signatureValide(corps, signature)).isTrue();
        assertThat(vrai.signatureValide(corps, signature.replace('a', 'b'))).isFalse();
        assertThat(vrai.signatureValide(corps, null)).isFalse();
        assertThat(new PaystackService("", "http://localhost:1", "XOF", 100, json).signatureValide(corps, signature)).isFalse();
        // Montants : Paystack compte en sous-unités
        assertThat(vrai.lire(json.readTree("{\"reference\":\"MT-1\",\"status\":\"success\",\"amount\":1500000,\"currency\":\"XOF\",\"channel\":\"card\"}")).montant())
                .isEqualTo(15000);
    }
}
