package mon_etab.ci.projet_mon_etab_v11.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@test.ci";      // créé par AdminBootstrap (profil test)
    private static final String ADMIN_PASSWORD = "AdminTest123!";
    private static final String ELEVE_EMAIL = "eleve@test.ci";
    private static final String ELEVE_PASSWORD = "EleveTest123!";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EleveRepository eleveRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void creerEleve() {
        if (eleveRepository.findByEmail(ELEVE_EMAIL).isEmpty()) {
            eleveRepository.save(Eleve.builder()
                    .nom("Test").prenom("Eleve").email(ELEVE_EMAIL)
                    .motDePasse(passwordEncoder.encode(ELEVE_PASSWORD))
                    .role(UserRole.STUDENT).nationalite("CI")
                    .build());
        }
    }

    // ---------- API REST (JWT) ----------

    @Test
    void apiRefuseLesRequetesSansJeton() throws Exception {
        mvc.perform(get("/api/eleves")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/notes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiRefuseUnJetonInvalide() throws Exception {
        mvc.perform(get("/api/eleves").header("Authorization", "Bearer pas.un.jeton"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mauvaisMotDePasseRenvoie401() throws Exception {
        mvc.perform(post("/api/authenticate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + ADMIN_EMAIL + "\",\"password\":\"faux\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jetonAdminDonneAccesALApi() throws Exception {
        String token = jeton(ADMIN_EMAIL, ADMIN_PASSWORD);
        mvc.perform(get("/api/eleves").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/api/utilisateurs").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void ancienneRouteDAuthentificationToujoursDisponible() throws Exception {
        mvc.perform(post("/api/Authencicate/authentication").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + ADMIN_EMAIL + "\",\"password\":\"" + ADMIN_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void eleveNePeutPasGererLesUtilisateurs() throws Exception {
        String token = jeton(ELEVE_EMAIL, ELEVE_PASSWORD);
        mvc.perform(get("/api/utilisateurs").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/dirigeants").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ELEVE_EMAIL))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void corsRefuseLesOriginesNonAutorisees() throws Exception {
        mvc.perform(options("/api/eleves")
                        .header("Origin", "https://site-malveillant.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
        mvc.perform(options("/api/eleves")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    // ---------- Application web (session + CSRF) ----------

    @Test
    void pagesPubliques() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void pagesProtegeesRedirigentVersLeLogin() throws Exception {
        mvc.perform(get("/dirigeant/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void connexionExigeLeJetonCsrf() throws Exception {
        mvc.perform(post("/login").param("username", ADMIN_EMAIL).param("password", ADMIN_PASSWORD))
                .andExpect(status().isForbidden());
        mvc.perform(post("/login").with(csrf()).param("username", ADMIN_EMAIL).param("password", ADMIN_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void mauvaisIdentifiantsSurLeFormulaire() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", ADMIN_EMAIL).param("password", "faux"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void enseignantNAccedePasALEspaceDirigeant() throws Exception {
        mvc.perform(get("/dirigeant/dashboard")).andExpect(status().isForbidden());
        mvc.perform(get("/parent/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void postSansCsrfRefuseSurLApplicationWeb() throws Exception {
        mvc.perform(post("/enseignant/appel/faire").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deconnexionParLien() throws Exception {
        mvc.perform(get("/logout")).andExpect(redirectedUrl("/login?logout"));
    }

    private String jeton(String email, String motDePasse) throws Exception {
        String body = mvc.perform(post("/api/authenticate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + email + "\",\"password\":\"" + motDePasse + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(body);
        return node.get("token").asText();
    }
}
