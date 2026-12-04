package mon_etab.ci.projet_mon_etab_v11.security;

import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = CompteControllerTest.EMAIL, roles = "STUDENT")
class CompteControllerTest {

    static final String EMAIL = "mdp@test.ci";
    private static final String ACTUEL = "Ancien-mdp-1";

    @Autowired MockMvc mvc;
    @Autowired EleveRepository eleveRepository;
    @Autowired UtilisateurRepository utilisateurRepository;
    @Autowired PasswordEncoder encoder;

    @BeforeEach
    void reinitialiser() {
        var eleve = eleveRepository.findByEmail(EMAIL).orElseGet(() -> Eleve.builder()
                .nom("Test").prenom("Mdp").email(EMAIL).role(UserRole.STUDENT).nationalite("CI").build());
        eleve.setMotDePasse(encoder.encode(ACTUEL));
        eleveRepository.save(eleve);
    }

    private String hash() {
        return utilisateurRepository.findByEmail(EMAIL).orElseThrow().getMotDePasse();
    }

    @Test
    void changeLeMotDePasse() throws Exception {
        mvc.perform(post("/compte/mot-de-passe").with(csrf())
                        .param("actuel", ACTUEL).param("nouveau", "Nouveau-mdp-2").param("confirmation", "Nouveau-mdp-2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/eleve/profil?success=Mot+de+passe+modifi%C3%A9."));
        assertThat(encoder.matches("Nouveau-mdp-2", hash())).isTrue();
    }

    @Test
    void refuseUnMauvaisMotDePasseActuel() throws Exception {
        mvc.perform(post("/compte/mot-de-passe").with(csrf())
                        .param("actuel", "faux").param("nouveau", "Nouveau-mdp-2").param("confirmation", "Nouveau-mdp-2"))
                .andExpect(status().is3xxRedirection());
        assertThat(encoder.matches(ACTUEL, hash())).isTrue();
    }

    @Test
    void refuseUneConfirmationDifferente() throws Exception {
        mvc.perform(post("/compte/mot-de-passe").with(csrf())
                .param("actuel", ACTUEL).param("nouveau", "Nouveau-mdp-2").param("confirmation", "Autre-mdp-3"));
        assertThat(encoder.matches(ACTUEL, hash())).isTrue();
    }

    @Test
    void refuseUnMotDePasseTropCourt() throws Exception {
        mvc.perform(post("/compte/mot-de-passe").with(csrf())
                .param("actuel", ACTUEL).param("nouveau", "court").param("confirmation", "court"));
        assertThat(encoder.matches(ACTUEL, hash())).isTrue();
    }

    @Test
    void exigeLeJetonCsrf() throws Exception {
        mvc.perform(post("/compte/mot-de-passe")
                        .param("actuel", ACTUEL).param("nouveau", "Nouveau-mdp-2").param("confirmation", "Nouveau-mdp-2"))
                .andExpect(status().isForbidden());
    }
}
