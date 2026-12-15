package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Mot de passe provisoire d'un parent, d'un enseignant ou d'un élève : chef d'établissement seulement. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:comptesweb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComptesWebTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired PasswordEncoder encodeur;
    private final RequestPostProcessor admin = user("direction@etab.ci").roles("ADMIN");
    private final RequestPostProcessor secretaire = user("secretaire@etab.ci").roles("STAFF").authorities(
            () -> "ROLE_STAFF", () -> "MODULE_ELEVES");
    private final RequestPostProcessor parent = user("parent@etab.ci").roles("PARENT");

    private MvcResult reinitialiser(Long id, RequestPostProcessor qui) throws Exception {
        return mvc.perform(post("/web-api/direction/comptes/" + id + "/mot-de-passe").with(qui).with(csrf())).andReturn();
    }

    @Test
    void motDePasseProvisoire() throws Exception {
        for (String email : new String[]{"parent@etab.ci", "prof@etab.ci", "eleve@etab.ci"}) {
            var u = utilisateurs.findByEmail(email).orElseThrow();
            MvcResult r = reinitialiser(u.getId(), admin);
            String texte = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(r.getResponse().getStatus()).as(texte).isEqualTo(200);
            JsonNode j = json.readTree(texte);
            String mdp = j.get("motDePasse").asText();
            assertThat(mdp).hasSize(10);
            assertThat(j.get("email").asText()).isEqualTo(email);
            assertThat(encodeur.matches(mdp, utilisateurs.findByEmail(email).orElseThrow().getMotDePasse())).isTrue();
        }
        var leParent = utilisateurs.findByEmail("parent@etab.ci").orElseThrow();
        // Réservé au chef d'établissement
        assertThat(reinitialiser(leParent.getId(), secretaire).getResponse().getStatus()).isEqualTo(403);
        assertThat(reinitialiser(leParent.getId(), parent).getResponse().getStatus()).isEqualTo(403);
        // Pas pour un compte de la direction, ni pour un compte inexistant
        var direction = utilisateurs.findAll().stream().filter(u -> u.getRole() == UserRole.ADMIN).findFirst().orElseThrow();
        assertThat(reinitialiser(direction.getId(), admin).getResponse().getStatus()).isEqualTo(403);
        assertThat(reinitialiser(999_999L, admin).getResponse().getStatus()).isEqualTo(404);
    }
}
