package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Cartes scolaires (API Angular) : chacun ne voit que les siennes ; photo changée par les mêmes personnes ; anciennes adresses redirigées. */
@SpringBootTest(properties = {"app.demo-data.enabled=true", "app.uploads.dir=target/uploads-test-cartes",
        "spring.datasource.url=jdbc:h2:mem:cartesweb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CartesWebTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EleveRepository eleves;
    private final RequestPostProcessor admin = user("direction@etab.ci").roles("ADMIN");
    private final RequestPostProcessor parent = user("parent@etab.ci").roles("PARENT");
    private final RequestPostProcessor eleve = user("eleve@etab.ci").roles("STUDENT");
    private final RequestPostProcessor prof = user("prof@etab.ci").roles("TEACHER");

    private MvcResult appel(MockHttpServletRequestBuilder r, RequestPostProcessor qui) throws Exception {
        return mvc.perform(r.with(qui).with(csrf())).andReturn();
    }

    private JsonNode ok(MockHttpServletRequestBuilder r, RequestPostProcessor qui) throws Exception {
        MvcResult m = appel(r, qui);
        String texte = m.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(m.getResponse().getStatus()).as(texte).isEqualTo(200);
        return json.readTree(texte);
    }

    private static MockMultipartFile png() throws Exception {
        var img = new BufferedImage(40, 50, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return new MockMultipartFile("photo", "photo.png", "image/png", out.toByteArray());
    }

    @Test
    void cartes() throws Exception {
        var moi = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        JsonNode maCarte = ok(get("/web-api/eleve/carte"), eleve);
        assertThat(maCarte.get("cartes").size()).isEqualTo(1);
        assertThat(maCarte.get("cartes").get(0).get("id").asLong()).isEqualTo(moi.getId());
        assertThat(maCarte.get("cartes").get(0).get("qrSvg").asText()).contains("<svg");
        assertThat(maCarte.get("entete").get("intitule").asText()).isNotBlank();

        JsonNode enfants = ok(get("/web-api/parent/cartes"), parent);
        assertThat(enfants.get("cartes").findValuesAsText("prenom")).isNotEmpty();
        long enfant = enfants.get("cartes").get(0).get("id").asLong();

        assertThat(ok(get("/web-api/direction/eleves/" + enfant + "/carte"), admin).get("cartes").size()).isEqualTo(1);
        long classe = eleves.findById(enfant).orElseThrow().getClasse().getId();
        assertThat(ok(get("/web-api/direction/classes/" + classe + "/cartes"), admin).get("cartes").size()).isGreaterThanOrEqualTo(1);

        // Droits
        assertThat(appel(get("/web-api/direction/eleves/" + enfant + "/carte"), parent).getResponse().getStatus()).isEqualTo(403);
        assertThat(appel(get("/web-api/parent/cartes"), prof).getResponse().getStatus()).isEqualTo(403);
        assertThat(appel(get("/web-api/direction/eleves/999999/carte"), admin).getResponse().getStatus()).isEqualTo(404);

        // Photo : le parent pour son enfant, pas pour un autre élève
        JsonNode apres = ok(multipart("/web-api/parent/cartes/" + enfant + "/photo").file(png()), parent);
        assertThat(apres.get("cartes").get(0).get("photoUrl").asText()).isNotBlank();
        long autre = eleves.findAll().stream().map(e -> e.getId())
                .filter(id -> enfants.get("cartes").findValuesAsText("id").stream().noneMatch(x -> x.equals(String.valueOf(id))))
                .findFirst().orElseThrow();
        assertThat(appel(multipart("/web-api/parent/cartes/" + autre + "/photo").file(png()), parent).getResponse().getStatus()).isEqualTo(403);
        ok(multipart("/web-api/eleve/carte/photo").file(png()), eleve);
        ok(multipart("/web-api/direction/eleves/" + enfant + "/carte/photo").file(png()), admin);
        // Fichier qui n'est pas une image : refusé avec un message
        var faux = new MockMultipartFile("photo", "x.png", "image/png", "pas une image".getBytes(StandardCharsets.UTF_8));
        assertThat(appel(multipart("/web-api/eleve/carte/photo").file(faux), eleve).getResponse().getStatus()).isEqualTo(400);

        // Anciennes adresses
        assertThat(appel(get("/parent/cartes"), parent).getResponse().getRedirectedUrl()).isEqualTo("/app/parent/cartes");
        assertThat(appel(get("/eleve/carte"), eleve).getResponse().getRedirectedUrl()).isEqualTo("/app/eleve/carte");
        assertThat(appel(get("/dirigeant/eleves/" + enfant + "/carte"), admin).getResponse().getRedirectedUrl())
                .isEqualTo("/app/direction/eleves/" + enfant + "/carte");
    }
}
