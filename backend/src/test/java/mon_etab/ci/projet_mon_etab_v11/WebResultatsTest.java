package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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

/** API Angular : bulletins, barème, UE, années scolaires, décisions de passage. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webresultats;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext // le barème et le calendrier sont gardés en mémoire
class WebResultatsTest {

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

    @Test
    void bulletinsBaremeEtUes() throws Exception {
        JsonNode b = lire(faire(get("/web-api/direction/bulletins"), null));
        assertThat(b.get("classes").size()).isPositive();
        assertThat(b.get("periodes").size()).isIn(2, 3);
        assertThat(faire(get("/web-api/direction/bulletins").param("periode", "9"), null).getResponse().getStatus()).isEqualTo(400);

        JsonNode p = lire(faire(get("/web-api/direction/bareme"), null));
        assertThat(p.get("personnalise").asBoolean()).isFalse();
        String bareme = "{\"systeme\":\"MOYENNES\",\"styleMention\":\"MENTIONS\",\"echelle\":20,\"seuilAdmission\":10,\"seuilMention1\":12,"
                + "\"seuilMention2\":14,\"seuilMention3\":16,\"seuilAvertissement\":0,\"afficherRang\":false,\"compensation\":false,\"noteEliminatoire\":null}";
        // Mentions décroissantes refusées
        assertThat(lire(faire(put("/web-api/direction/bareme"), bareme.replace("\"seuilMention2\":14", "\"seuilMention2\":11"))).get("message").asText()).contains("croissant");
        JsonNode e = lire(faire(put("/web-api/direction/bareme"), bareme));
        assertThat(e.get("personnalise").asBoolean()).isTrue();
        assertThat(e.get("bareme").get("styleMention").asText()).isEqualTo("MENTIONS");
        assertThat(lire(faire(post("/web-api/direction/bareme/retablir"), null)).get("personnalise").asBoolean()).isFalse();

        long classeId = b.get("classes").get(0).get("id").asLong();
        assertThat(lire(faire(post("/web-api/direction/ues/classes/" + classeId), "{\"code\":\"ue1\",\"intitule\":\"Fondamentaux\",\"credits\":0}"))
                .get("message").asText()).contains("crédits");
        JsonNode ue = lire(faire(post("/web-api/direction/ues/classes/" + classeId), "{\"code\":\"ue1\",\"intitule\":\"Fondamentaux\",\"credits\":6}"));
        assertThat(ue.get("code").asText()).isEqualTo("UE1");
        assertThat(faire(post("/web-api/direction/ues/classes/" + classeId), "{\"code\":\"UE1\",\"intitule\":\"Doublon\",\"credits\":6}").getResponse().getStatus()).isEqualTo(400);
        JsonNode page = lire(faire(get("/web-api/direction/ues/classes/" + classeId), null));
        if (page.get("matieres").size() > 0) {
            long mc = page.get("matieres").get(0).get("id").asLong();
            JsonNode apres = lire(faire(put("/web-api/direction/ues/classes/" + classeId + "/affectations"), "{\"" + mc + "\":" + ue.get("id").asLong() + "}"));
            assertThat(apres.get("matieres").get(0).get("ueId").asLong()).isEqualTo(ue.get("id").asLong());
        }
        // Une UE d'une autre classe est refusée
        long autre = b.get("classes").get(1).get("id").asLong();
        JsonNode pageAutre = lire(faire(get("/web-api/direction/ues/classes/" + autre), null));
        if (pageAutre.get("matieres").size() > 0) {
            long mc = pageAutre.get("matieres").get(0).get("id").asLong();
            assertThat(faire(put("/web-api/direction/ues/classes/" + autre + "/affectations"), "{\"" + mc + "\":" + ue.get("id").asLong() + "}").getResponse().getStatus()).isEqualTo(400);
        }
        assertThat(faire(delete("/web-api/direction/ues/" + ue.get("id").asLong()), null).getResponse().getStatus()).isEqualTo(200);

        JsonNode j = lire(faire(get("/web-api/direction/journal").param("domaine", "PARAMETRES"), null));
        assertThat(j.toString()).contains("Barème modifié").contains("Unités d'enseignement");
    }

    @Test
    void anneesEtPassage() throws Exception {
        JsonNode a = lire(faire(get("/web-api/direction/annees"), null));
        assertThat(a.get("courante").get("statut").asText()).isEqualTo("EN_COURS");
        JsonNode prop = a.get("proposition");
        assertThat(prop.isNull()).isFalse();

        // Préparer l'année suivante : libellé invalide refusé
        String saisie = "{\"libelle\":\"" + prop.get("libelle").asText() + "\",\"dateDebut\":\"" + prop.get("dateDebut").asText() + "\",\"dateFin\":\""
                + prop.get("dateFin").asText() + "\",\"decoupage\":\"SEMESTRES\"}";
        assertThat(faire(post("/web-api/direction/annees"), saisie.replace(prop.get("libelle").asText(), "prochaine")).getResponse().getStatus()).isEqualTo(400);
        JsonNode apres = lire(faire(post("/web-api/direction/annees"), saisie));
        JsonNode suivante = apres.get("suivante");
        assertThat(suivante.get("periodes").size()).isEqualTo(2);

        // Verrouiller puis rouvrir une période de l'année en cours
        long periode = a.get("courante").get("periodes").get(0).get("id").asLong();
        assertThat(lire(faire(post("/web-api/direction/annees/periodes/" + periode + "/verrou"), "{\"verrou\":true}"))
                .get("courante").get("periodes").get(0).get("verrouillee").asBoolean()).isTrue();
        faire(post("/web-api/direction/annees/periodes/" + periode + "/verrou"), "{\"verrou\":false}");

        // Clôture refusée tant que les décisions manquent
        assertThat(lire(faire(post("/web-api/direction/annees/cloturer"), null)).get("message").asText()).contains("Décisions manquantes");

        // Décisions d'une classe : une classe suivante est exigée pour un admis
        JsonNode classe = apres.get("etatPassage").findValues("eleves").stream().anyMatch(n -> n.asLong() > 0)
                ? java.util.stream.StreamSupport.stream(apres.get("etatPassage").spliterator(), false).filter(n -> n.get("eleves").asLong() > 0).findFirst().orElseThrow()
                : null;
        assertThat(classe).isNotNull();
        long cid = classe.get("id").asLong();
        JsonNode pp = lire(faire(get("/web-api/direction/annees/passage/" + cid), null));
        StringBuilder sans = new StringBuilder("["), avec = new StringBuilder("[");
        for (JsonNode l : pp.get("lignes")) {
            if (sans.length() > 1) { sans.append(','); avec.append(','); }
            sans.append("{\"eleveId\":").append(l.get("eleveId").asLong()).append(",\"decision\":\"ADMIS\"}");
            avec.append("{\"eleveId\":").append(l.get("eleveId").asLong()).append(",\"decision\":\"ADMIS\",\"classeSuivanteId\":").append(cid).append('}');
        }
        assertThat(lire(faire(put("/web-api/direction/annees/passage/" + cid), sans + "]")).get("message").asText()).contains("classe de l'an prochain");
        JsonNode ok = lire(faire(put("/web-api/direction/annees/passage/" + cid), avec + "]"));
        assertThat(ok.get("dejaEnregistre").asBoolean()).isTrue();

        // L'année en préparation peut être supprimée
        assertThat(lire(faire(delete("/web-api/direction/annees/" + suivante.get("id").asLong()), null)).get("suivante").isNull()).isTrue();

        // Droits : module Pédagogie oui, module Finances non
        assertThat(faire(get("/web-api/direction/annees"), null, user("p@etab.ci").authorities(() -> "MODULE_PEDAGOGIE")).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(get("/web-api/direction/bareme"), null, user("f@etab.ci").authorities(() -> "MODULE_FINANCES")).getResponse().getStatus()).isEqualTo(403);
    }
}
