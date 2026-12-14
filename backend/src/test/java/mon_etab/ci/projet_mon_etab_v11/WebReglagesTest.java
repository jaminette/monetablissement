package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API Angular : paramètres, sauvegardes, banque (contrôles avant appel), profil et double authentification, fiche élève. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webreglages;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext // le barème est gardé en mémoire et suit le type d'établissement
class WebReglagesTest {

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

    private int statut(MockHttpServletRequestBuilder r, String corps, String module) throws Exception {
        return faire(r, corps, user("x@etab.ci").authorities(() -> module)).getResponse().getStatus();
    }

    private MvcResult fiche(String url, String donnees) throws Exception {
        return mvc.perform(multipart(url).file(new MockMultipartFile("donnees", "", "application/json", donnees.getBytes(StandardCharsets.UTF_8)))
                .with(admin).with(csrf())).andReturn();
    }

    @Test
    void parametresSauvegardesEtBanque() throws Exception {
        JsonNode p = lire(faire(get("/web-api/direction/parametres"), null));
        assertThat(p.get("types").size()).isEqualTo(4);
        String saisie = "{\"nom\":\"Lycée moderne de Cocody\",\"sigle\":\"LMC\",\"typeEtablissement\":\"SECONDAIRE\",\"ville\":\"Abidjan\","
                + "\"email\":\"contact@lmc.ci\",\"siteWeb\":\"https://lmc.ci\",\"fraisInscription\":25000,\"devise\":\"xof\"}";
        assertThat(lire(faire(put("/web-api/direction/parametres"), saisie.replace("contact@lmc.ci", "pas-un-mail"))).get("message").asText()).contains("e-mail");
        assertThat(lire(faire(put("/web-api/direction/parametres"), saisie.replace("\"xof\"", "\"francs\""))).get("message").asText()).contains("trois lettres");
        assertThat(faire(put("/web-api/direction/parametres"), saisie.replace("SECONDAIRE", "LYCEE")).getResponse().getStatus()).isEqualTo(400);
        JsonNode e = lire(faire(put("/web-api/direction/parametres"), saisie));
        assertThat(e.get("p").get("nom").asText()).isEqualTo("Lycée moderne de Cocody");
        assertThat(e.get("p").get("devise").asText()).isEqualTo("XOF");
        assertThat(lire(faire(get("/web-api/direction/journal").param("domaine", "PARAMETRES"), null)).toString())
                .contains("Paramètres de l'établissement").contains("frais d'inscription");

        // Sauvegardes : indisponibles hors PostgreSQL
        JsonNode s = lire(faire(get("/web-api/direction/sauvegardes"), null));
        assertThat(s.get("disponible").asBoolean()).isFalse();
        assertThat(lire(faire(post("/web-api/direction/sauvegardes"), null)).get("message").asText()).contains("PostgreSQL");

        // Banque : contrôles faits avant tout appel à la banque
        assertThat(lire(faire(post("/web-api/direction/banque/virement"), "{\"type\":\"CADEAU\",\"compteDebite\":\"A\",\"compteCredite\":\"B\",\"montant\":10}"))
                .get("message").asText()).contains("Nature");
        assertThat(lire(faire(post("/web-api/direction/banque/virement"), "{\"type\":\"TRANSFER\",\"compteDebite\":\"A\",\"compteCredite\":\"A\",\"montant\":10}"))
                .get("message").asText()).contains("différents");
        assertThat(lire(faire(post("/web-api/direction/banque/paie"), "{\"etablissementId\":\"EST-1\",\"mois\":\"\"}")).get("message").asText()).contains("mois");
        assertThat(lire(faire(post("/web-api/direction/banque/associer"), "{\"compteId\":\" \"}")).get("message").asText()).contains("compte");

        // Droits : paramètres et sauvegardes réservés à la direction, banque aux finances
        assertThat(statut(get("/web-api/direction/parametres"), null, "MODULE_PILOTAGE")).isEqualTo(403);
        assertThat(statut(get("/web-api/direction/sauvegardes"), null, "MODULE_FINANCES")).isEqualTo(403);
        assertThat(statut(post("/web-api/direction/banque/paie"), "{}", "MODULE_FINANCES")).isEqualTo(400);
        assertThat(statut(post("/web-api/direction/banque/paie"), "{}", "MODULE_ELEVES")).isEqualTo(403);
    }

    @Test
    void profilMotDePasseEtDoubleAuthentification() throws Exception {
        RequestPostProcessor prof = user("prof@etab.ci").roles("TEACHER");
        MockHttpSession session = new MockHttpSession();
        JsonNode p = lire(mvc.perform(get("/web-api/compte/profil").session(session).with(prof)).andReturn());
        assertThat(p.get("email").asText()).isEqualTo("prof@etab.ci");
        assertThat(p.get("doubleAuthActive").asBoolean()).isFalse();

        String mdp = "{\"actuel\":\"%s\",\"nouveau\":\"%s\",\"confirmation\":\"%s\"}";
        assertThat(lire(faire(post("/web-api/compte/mot-de-passe"), mdp.formatted("mauvais", "NouveauMdp2026", "NouveauMdp2026"), prof)).get("message").asText()).contains("incorrect");
        assertThat(lire(faire(post("/web-api/compte/mot-de-passe"), mdp.formatted("123456", "court", "court"), prof)).get("message").asText()).contains("8 caractères");
        assertThat(lire(faire(post("/web-api/compte/mot-de-passe"), mdp.formatted("123456", "NouveauMdp2026", "Autre2026xx"), prof)).get("message").asText()).contains("confirmation");
        assertThat(faire(post("/web-api/compte/mot-de-passe"), mdp.formatted("123456", "NouveauMdp2026", "NouveauMdp2026"), prof).getResponse().getStatus()).isEqualTo(200);

        // Activation : code envoyé (gardé en session), code faux refusé, annulation
        JsonNode a = lire(mvc.perform(post("/web-api/compte/double-auth/activer").session(session).with(prof).with(csrf())).andReturn());
        assertThat(a.get("activationEnCours").isNull()).isFalse();
        MvcResult faux = mvc.perform(post("/web-api/compte/double-auth/confirmer").session(session).with(prof).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"000000\"}")).andReturn();
        assertThat(faux.getResponse().getStatus()).isEqualTo(400);
        JsonNode an = lire(mvc.perform(post("/web-api/compte/double-auth/annuler").session(session).with(prof).with(csrf())).andReturn());
        assertThat(an.get("activationEnCours").isNull()).isTrue();
        assertThat(an.get("doubleAuthActive").asBoolean()).isFalse();

        assertThat(lire(faire(get("/web-api/direction/journal").param("domaine", "COMPTES"), null)).toString()).contains("Changement de son mot de passe");
    }

    @Test
    void ficheEleve() throws Exception {
        JsonNode c = lire(faire(get("/web-api/direction/eleves/choix"), null));
        long classeId = c.get("classes").get(0).get("id").asLong();
        String base = "{\"prenom\":\"Awa\",\"nom\":\"Traoré\",\"sexe\":\"F\",\"nationalite\":\"Ivoirienne\",\"classeId\":" + classeId
                + ",\"email\":\"awa.traore@etab.ci\",\"motDePasse\":\"MotDePasse2026\",\"modeParent\":\"nouveau\",\"parent\":{\"prenom\":\"Moussa\","
                + "\"nom\":\"Traoré\",\"email\":\"moussa.traore@etab.ci\",\"motDePasse\":\"ParentMdp2026\",\"telephone\":\"+225 07 00 00 00 01\"}}";
        // Contrôles : mot de passe, classe, e-mail déjà pris, parent sans mot de passe
        assertThat(lire(fiche("/web-api/direction/eleves", base.replace("MotDePasse2026", "court"))).get("message").asText()).contains("8 caractères");
        assertThat(lire(fiche("/web-api/direction/eleves", base.replace("\"classeId\":" + classeId, "\"classeId\":null"))).get("message").asText()).contains("classe");
        assertThat(lire(fiche("/web-api/direction/eleves", base.replace("awa.traore@etab.ci", "eleve@etab.ci"))).get("message").asText()).contains("déjà utilisée");
        assertThat(lire(fiche("/web-api/direction/eleves", base.replace("ParentMdp2026", ""))).get("message").asText()).contains("parent");

        JsonNode e = lire(fiche("/web-api/direction/eleves", base));
        long id = e.get("id").asLong();
        assertThat(e.get("classeId").asLong()).isEqualTo(classeId);
        assertThat(e.get("sexe").asText()).isEqualTo("F");
        assertThat(e.get("parent").asText()).isEqualTo("Moussa Traoré");

        JsonNode m = lire(fiche("/web-api/direction/eleves/" + id, base.replace("\"prenom\":\"Awa\"", "\"prenom\":\"Awa Marie\"").replace("\"sexe\":\"F\"", "\"sexe\":\"FEMME\"")));
        assertThat(m.get("prenom").asText()).isEqualTo("Awa Marie");
        assertThat(m.get("sexe").asText()).isEqualTo("F");
        assertThat(lire(faire(get("/web-api/direction/eleves/" + id), null)).get("prenom").asText()).isEqualTo("Awa Marie");
        assertThat(faire(get("/web-api/direction/eleves/999999"), null).getResponse().getStatus()).isEqualTo(404);
        assertThat(lire(faire(get("/web-api/direction/journal").param("domaine", "SCOLARITE"), null)).toString()).contains("Awa Marie");

        // Droits : la pédagogie voit la liste, pas la fiche
        assertThat(statut(get("/web-api/direction/eleves"), null, "MODULE_PEDAGOGIE")).isEqualTo(200);
        assertThat(statut(get("/web-api/direction/eleves/" + id), null, "MODULE_PEDAGOGIE")).isEqualTo(403);
        assertThat(statut(get("/web-api/direction/eleves/" + id), null, "MODULE_ELEVES")).isEqualTo(200);
    }
}
