package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.repository.JournalActionRepository;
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

/** API Angular : classes, matières et coefficients, filières (droits, règles, journal). */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webpedago;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebPedagogieTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JournalActionRepository journal;

    private final RequestPostProcessor admin = user("admin@gmail.com").roles("ADMIN");

    private MvcResult faire(MockHttpServletRequestBuilder r, RequestPostProcessor qui, String corps) throws Exception {
        if (corps != null) r = r.contentType(MediaType.APPLICATION_JSON).content(corps);
        return mvc.perform(r.with(qui).with(csrf())).andReturn();
    }

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void filieresEtClasses() throws Exception {
        assertThat(faire(post("/web-api/direction/filieres"), admin, "{\"nom\":\" \"}").getResponse().getStatus()).isEqualTo(400);
        JsonNode f = lire(faire(post("/web-api/direction/filieres"), admin, "{\"nom\":\"Informatique\",\"code\":\"info\",\"dureeAnnees\":3}"));
        assertThat(f.get("code").asText()).isEqualTo("INFO");
        long fid = f.get("id").asLong();

        JsonNode c = lire(faire(post("/web-api/direction/classes"), admin, "{\"nom\":\"L1 Info A\",\"filiereId\":" + fid + ",\"niveau\":\"L1\"}"));
        long cid = c.get("id").asLong();
        assertThat(c.get("filiereCode").asText()).isEqualTo("INFO");
        // Filière utilisée : suppression refusée avec un message clair
        MvcResult refus = faire(delete("/web-api/direction/filieres/" + fid), admin, null);
        assertThat(refus.getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(refus).get("message").asText()).contains("classe(s) y sont rattachées");

        assertThat(lire(faire(put("/web-api/direction/classes/" + cid), admin, "{\"nom\":\"L1 Info B\",\"filiereId\":" + fid + "}")).get("nom").asText())
                .isEqualTo("L1 Info B");
        assertThat(faire(delete("/web-api/direction/classes/" + cid), admin, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(delete("/web-api/direction/filieres/" + fid), admin, null).getResponse().getStatus()).isEqualTo(200);

        // Classe avec élèves (données de démonstration) : refus
        JsonNode classes = lire(faire(get("/web-api/direction/classes/detail"), admin, null)).get("classes");
        JsonNode pleine = null;
        for (JsonNode x : classes) if (x.get("eleves").size() > 0) pleine = x;
        assertThat(pleine).isNotNull();
        MvcResult r = faire(delete("/web-api/direction/classes/" + pleine.get("id").asLong()), admin, null);
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(r).get("message").asText()).contains("Changez-les de classe");

        assertThat(journal.findAll().stream().filter(j -> "admin@gmail.com".equals(j.getAuteur()) && j.getDetail() != null)
                .map(j -> j.getDetail())).contains("Classe « L1 Info A » créée", "Classe « L1 Info B » supprimée", "Filière « Informatique » supprimée");
    }

    @Test
    void matieresEtCoefficients() throws Exception {
        long mid = lire(faire(post("/web-api/direction/matieres"), admin, "{\"nom\":\"Philosophie\"}")).get("id").asLong();
        JsonNode d = lire(faire(get("/web-api/direction/matieres"), admin, null));
        long cid = d.get("classes").get(0).get("id").asLong();
        assertThat(faire(put("/web-api/direction/matieres/" + mid + "/classes/" + cid + "/coefficient"), admin, "{\"coefficient\":25}").getResponse().getStatus()).isEqualTo(400);
        assertThat(faire(put("/web-api/direction/matieres/" + mid + "/classes/" + cid + "/coefficient"), admin, "{\"coefficient\":3.5}").getResponse().getStatus()).isEqualTo(200);
        assertThat(lire(faire(get("/web-api/direction/matieres"), admin, null)).get("coefficients").get(mid + "-" + cid).asDouble()).isEqualTo(3.5);
        assertThat(lire(faire(put("/web-api/direction/matieres/" + mid), admin, "{\"nom\":\"Philosophie générale\"}")).get("nom").asText()).isEqualTo("Philosophie générale");
    }

    @Test
    void droitsParDomaine() throws Exception {
        var eleves = user("sec@etab.ci").authorities(() -> "ROLE_STAFF", () -> "MODULE_ELEVES");
        var pedago = user("ped@etab.ci").authorities(() -> "ROLE_STAFF", () -> "MODULE_PEDAGOGIE");
        // Le domaine Élèves consulte les classes mais ne les modifie pas
        assertThat(faire(get("/web-api/direction/classes/detail"), eleves, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(post("/web-api/direction/classes"), eleves, "{\"nom\":\"X\"}").getResponse().getStatus()).isEqualTo(403);
        assertThat(faire(get("/web-api/direction/matieres"), eleves, null).getResponse().getStatus()).isEqualTo(403);
        assertThat(faire(get("/web-api/direction/filieres"), pedago, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(faire(get("/web-api/direction/matieres"), user("prof@etab.ci").roles("TEACHER"), null).getResponse().getStatus()).isEqualTo(403);
    }
}
