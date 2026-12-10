package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API Angular : enseignants, parents, statistiques. */
@SpringBootTest(properties = {"app.demo-data.enabled=true", "app.uploads.dir=target/uploads-test",
        "spring.datasource.url=jdbc:h2:mem:webpersonnes;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebPersonnesTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    private final RequestPostProcessor admin = user("admin@gmail.com").roles("ADMIN");

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private MvcResult envoyer(String url, String donnees, MockMultipartFile photo) throws Exception {
        var req = multipart(url).file(new MockMultipartFile("donnees", "", MediaType.APPLICATION_JSON_VALUE, donnees.getBytes(StandardCharsets.UTF_8)));
        if (photo != null) req = req.file(photo);
        return mvc.perform(req.with(admin).with(csrf())).andReturn();
    }

    @Test
    void enseignants() throws Exception {
        JsonNode choix = lire(mvc.perform(get("/web-api/direction/enseignants/choix").with(admin)).andReturn());
        long c1 = choix.get("classes").get(0).get("id").asLong(), m1 = choix.get("matieres").get(0).get("id").asLong();

        MvcResult doublon = envoyer("/web-api/direction/enseignants",
                "{\"prenom\":\"A\",\"nom\":\"B\",\"email\":\"prof@etab.ci\",\"motDePasse\":\"Motdepasse1\"}", null);
        assertThat(doublon.getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(doublon).get("message").asText()).contains("déjà utilisée");
        assertThat(lire(envoyer("/web-api/direction/enseignants", "{\"prenom\":\"A\",\"nom\":\"B\",\"email\":\"n@etab.ci\",\"motDePasse\":\"court\"}", null))
                .get("message").asText()).contains("8 caractères");

        var png = new MockMultipartFile("photo", "p.png", "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 0});
        MvcResult cree = envoyer("/web-api/direction/enseignants", "{\"prenom\":\"Awa\",\"nom\":\"Koné\",\"email\":\"Awa.Kone@Etab.ci\",\"motDePasse\":\"Motdepasse1\","
                + "\"sexe\":\"FEMME\",\"salaire\":250000,\"classeIds\":[" + c1 + "],\"matiereIds\":[" + m1 + "]}", png);
        assertThat(cree.getResponse().getStatus()).isEqualTo(200);
        JsonNode liste = lire(mvc.perform(get("/web-api/direction/enseignants").with(admin)).andReturn());
        JsonNode awa = null;
        for (JsonNode e : liste) if ("awa.kone@etab.ci".equals(e.get("email").asText())) awa = e;
        assertThat(awa).isNotNull();
        assertThat(awa.get("sexe").asText()).isEqualTo("F");
        assertThat(awa.get("classes").size()).isEqualTo(1);
        long id = awa.get("id").asLong();

        // Tout décocher retire bien les classes et matières
        JsonNode modif = lire(envoyer("/web-api/direction/enseignants/" + id, "{\"prenom\":\"Awa\",\"nom\":\"Koné\",\"email\":\"awa.kone@etab.ci\",\"classeIds\":[],\"matiereIds\":[]}", null));
        assertThat(modif.get("classes").size()).isZero();
        assertThat(modif.get("matieres").size()).isZero();
        assertThat(mvc.perform(delete("/web-api/direction/enseignants/" + id).with(admin).with(csrf())).andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void parentsEtStatistiques() throws Exception {
        JsonNode parents = lire(mvc.perform(get("/web-api/direction/parents").with(admin)).andReturn());
        JsonNode marie = parents.get(0);
        assertThat(marie.get("enfants").size()).isPositive();
        long id = marie.get("id").asLong();
        MvcResult refus = mvc.perform(delete("/web-api/direction/parents/" + id).with(admin).with(csrf())).andReturn();
        assertThat(refus.getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(refus).get("message").asText()).contains("enfant(s)");

        MvcResult m = mvc.perform(put("/web-api/direction/parents/" + id).with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"prenom\":\"Marie\",\"nom\":\"Dupont\",\"email\":\"" + marie.get("email").asText() + "\",\"ville\":\"Abidjan\",\"sexe\":\"F\"}")).andReturn();
        assertThat(lire(m).get("ville").asText()).isEqualTo("Abidjan");

        JsonNode s = lire(mvc.perform(get("/web-api/direction/statistiques").with(admin)).andReturn());
        assertThat(s.get("eleves").asLong()).isPositive();
        assertThat(s.get("parClasse").size()).isEqualTo(s.get("classes").asInt());
    }

    @Test
    void droits() throws Exception {
        var finances = user("eco@etab.ci").authorities(() -> "ROLE_STAFF", () -> "MODULE_FINANCES");
        var personnel = user("rh@etab.ci").authorities(() -> "ROLE_STAFF", () -> "MODULE_PERSONNEL");
        assertThat(mvc.perform(get("/web-api/direction/enseignants").with(finances)).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/direction/enseignants").with(personnel)).andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(mvc.perform(get("/web-api/direction/parents").with(personnel)).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/direction/statistiques").with(personnel)).andReturn().getResponse().getStatus()).isEqualTo(403);
    }
}
