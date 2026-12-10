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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API Angular : cours, conflits d'horaire, emplois du temps. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webcours;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebCoursTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    private final RequestPostProcessor admin = user("admin@gmail.com").roles("ADMIN");

    private MvcResult faire(MockHttpServletRequestBuilder r, String corps) throws Exception {
        if (corps != null) r = r.contentType(MediaType.APPLICATION_JSON).content(corps);
        return mvc.perform(r.with(admin).with(csrf())).andReturn();
    }

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void planificationEtConflits() throws Exception {
        JsonNode choix = lire(faire(get("/web-api/direction/cours/choix"), null));
        long m = choix.get("matieres").get(0).get("id").asLong();
        long c1 = choix.get("classes").get(0).get("id").asLong(), c2 = choix.get("classes").get(1).get("id").asLong();
        long e = choix.get("enseignants").get(0).get("id").asLong();
        String base = "\"matiereId\":" + m + ",\"enseignantId\":" + e + ",\"jour\":\"SATURDAY\",\"heureDebut\":\"10:00\",\"dureeEnMinutes\":60,\"salle\":\"Salle 9\"";

        assertThat(lire(faire(post("/web-api/direction/cours"), "{" + base + "}")).get("message").asText()).contains("matière, la classe");
        assertThat(lire(faire(post("/web-api/direction/cours"), "{" + base.replace("10:00", "05:00") + ",\"classeId\":" + c1 + "}")).get("message").asText())
                .contains("entre 6 h et 21 h");

        JsonNode cree = lire(faire(post("/web-api/direction/cours"), "{" + base + ",\"classeId\":" + c1 + "}"));
        long id = cree.get("id").asLong();
        assertThat(cree.get("heureDebut").asText()).isEqualTo("10:00");

        // Même enseignant et même salle, autre classe, créneau qui chevauche : conflits signalés
        JsonNode k = lire(faire(post("/web-api/direction/cours/conflits"), "{" + base.replace("10:00", "10:30") + ",\"classeId\":" + c2 + "}"));
        assertThat(k.get("enseignant").size()).isEqualTo(1);
        assertThat(k.get("salle").size()).isEqualTo(1);
        assertThat(k.get("classe").size()).isZero();
        // Le cours lui-même n'est pas en conflit avec sa propre modification
        assertThat(lire(faire(post("/web-api/direction/cours/conflits"), "{" + base + ",\"classeId\":" + c1 + ",\"coursId\":" + id + "}")).get("enseignant").size()).isZero();
        // L'enregistrement d'un cours en conflit est refusé
        MvcResult refus = faire(post("/web-api/direction/cours"), "{" + base.replace("10:00", "10:30") + ",\"classeId\":" + c2 + "}");
        assertThat(refus.getResponse().getStatus()).isEqualTo(400);

        assertThat(lire(faire(get("/web-api/direction/cours").param("classeId", String.valueOf(c1)), null)).findValues("id").stream().map(JsonNode::asLong)).contains(id);
        assertThat(lire(faire(put("/web-api/direction/cours/" + id), "{" + base.replace("10:00", "14:00") + ",\"classeId\":" + c1 + "}")).get("heureDebut").asText()).isEqualTo("14:00");
        assertThat(faire(delete("/web-api/direction/cours/" + id), null).getResponse().getStatus()).isEqualTo(200);
    }
}
