package mon_etab.ci.projet_mon_etab_v11;

import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.JournalActionRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.EnvoiMail;
import mon_etab.ci.projet_mon_etab_v11.service.MotDePasseOublieService;
import mon_etab.ci.projet_mon_etab_v11.service.SauvegardeService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Point 7 : journal des actions, mot de passe oublié, double authentification, sauvegardes. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:securite;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecuriteTest {

    @Autowired MockMvc mvc;
    @Autowired JournalActionRepository journal;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired SauvegardeService sauvegardes;
    @MockitoBean EnvoiMail mail;

    private boolean journalContient(String auteur, String action) {
        return journal.findAll().stream().anyMatch(j -> auteur.equals(j.getAuteur()) && action.equals(j.getAction()));
    }

    @Test
    void journalDesConnexionsEtDesActions() throws Exception {
        mvc.perform(formLogin("/login").user("prof@etab.ci").password("mauvais"));
        mvc.perform(formLogin("/login").user("prof@etab.ci").password("123456")).andExpect(authenticated());
        assertThat(journalContient("prof@etab.ci", "Échec de connexion")).isTrue();
        assertThat(journalContient("prof@etab.ci", "Connexion")).isTrue();

        var admin = user("admin@gmail.com").roles("ADMIN");
        mvc.perform(post("/dirigeant/bareme/retablir").with(admin).with(csrf()));
        var ligne = journal.findAll().stream().filter(j -> "Barème rétabli".equals(j.getAction())).findFirst().orElseThrow();
        assertThat(ligne.getAuteur()).isEqualTo("admin@gmail.com");
        assertThat(ligne.getDomaine()).isEqualTo(DomaineJournal.PARAMETRES);

        String page = mvc.perform(get("/dirigeant/journal").with(admin)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(page).contains("Barème rétabli").contains("Échec de connexion").contains("Échecs de connexion ces dernières 24 h");
        var csv = mvc.perform(get("/dirigeant/journal/export.csv").param("du", "2000-01-01").param("au", "2100-01-01").with(admin)).andReturn().getResponse();
        assertThat(csv.getStatus()).isEqualTo(200);
        assertThat(csv.getContentAsString(StandardCharsets.UTF_8)).contains("Barème rétabli");
        // Réservé au chef d'établissement
        assertThat(mvc.perform(get("/dirigeant/journal").with(user("prof@etab.ci").roles("TEACHER"))).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void motDePasseOublie() throws Exception {
        when(mail.envoyer(anyString(), anyString(), anyString())).thenReturn(true);
        mvc.perform(post("/mot-de-passe-oublie").param("email", "parent@etab.ci").with(csrf()));
        ArgumentCaptor<String> texte = ArgumentCaptor.forClass(String.class);
        verify(mail).envoyer(eq("parent@etab.ci"), anyString(), texte.capture());
        var m = Pattern.compile("/reinitialiser\\?jeton=([A-Za-z0-9_-]+)").matcher(texte.getValue());
        assertThat(m.find()).isTrue();
        String jeton = m.group(1);

        // Adresse inconnue : même réponse, aucun e-mail
        String rep = mvc.perform(post("/mot-de-passe-oublie").param("email", "personne@nulle.part").with(csrf())).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(rep).contains("Si un compte existe");
        verify(mail, times(1)).envoyer(anyString(), anyString(), anyString());

        assertThat(mvc.perform(get("/reinitialiser").param("jeton", jeton)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("name=\"nouveau\"");
        String court = mvc.perform(post("/reinitialiser").param("jeton", jeton).param("nouveau", "court").param("confirmation", "court").with(csrf()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(court).contains("au moins 8 caractères");
        assertThat(mvc.perform(post("/reinitialiser").param("jeton", jeton).param("nouveau", "Parent2026!").param("confirmation", "Parent2026!").with(csrf()))
                .andReturn().getResponse().getRedirectedUrl()).isEqualTo("/login?reinitialise");
        mvc.perform(formLogin("/login").user("parent@etab.ci").password("Parent2026!")).andExpect(authenticated());
        // Lien à usage unique
        assertThat(mvc.perform(get("/reinitialiser").param("jeton", jeton)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("plus valable");
        assertThat(journalContient("parent@etab.ci", "Mot de passe réinitialisé par lien")).isTrue();
    }

    @Test
    void limiteDesDemandesDeReinitialisation(@Autowired MotDePasseOublieService service) {
        when(mail.envoyer(anyString(), anyString(), anyString())).thenReturn(true);
        assertThat(service.demander("eleve@etab.ci", "http://x")).isNotNull();
        assertThat(service.demander("eleve@etab.ci", "http://x")).isNotNull();
        assertThat(service.demander("eleve@etab.ci", "http://x")).isNotNull();
        assertThat(service.demander("eleve@etab.ci", "http://x")).isNull(); // 4e demande dans l'heure
        assertThat(service.demander("inconnu@etab.ci", "http://x")).isNull();
    }

    @Test
    void doubleAuthentificationDeLaDirection() throws Exception {
        when(mail.envoyer(anyString(), anyString(), anyString())).thenReturn(true);
        var admin = utilisateurs.findByEmail("admin@gmail.com").orElseThrow();
        admin.setDoubleAuth(true);
        utilisateurs.save(admin);
        try {
            var login = mvc.perform(formLogin("/login").user("admin@gmail.com").password("123456")).andReturn();
            assertThat(login.getResponse().getRedirectedUrl()).isEqualTo("/verification");
            MockHttpSession session = (MockHttpSession) login.getRequest().getSession();

            // Tant que le code n'est pas saisi, aucune page de l'espace n'est accessible
            assertThat(mvc.perform(get("/dirigeant/dashboard").session(session)).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/verification");

            ArgumentCaptor<String> sujet = ArgumentCaptor.forClass(String.class);
            verify(mail, atLeastOnce()).envoyer(eq("admin@gmail.com"), sujet.capture(), anyString());
            var m = Pattern.compile("(\\d{6})").matcher(sujet.getValue());
            assertThat(m.find()).isTrue();
            String code = m.group(1);
            String faux = code.equals("000000") ? "111111" : "000000";

            String erreur = mvc.perform(post("/verification").param("code", faux).session(session).with(csrf())).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(erreur).contains("Code incorrect").contains("4 essai(s) restant(s)");
            assertThat(mvc.perform(post("/verification").param("code", code).session(session).with(csrf())).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/");
            assertThat(mvc.perform(get("/dirigeant/dashboard").session(session)).andReturn().getResponse().getStatus()).isEqualTo(200);
            assertThat(journalContient("admin@gmail.com", "Double authentification réussie")).isTrue();

            // Cinq erreurs : session fermée
            var login2 = mvc.perform(formLogin("/login").user("admin@gmail.com").password("123456")).andReturn();
            MockHttpSession s2 = (MockHttpSession) login2.getRequest().getSession();
            String dernier = null;
            for (int i = 0; i < 5; i++) {
                dernier = mvc.perform(post("/verification").param("code", "999999".equals(code) ? "888888" : "999999").session(s2).with(csrf()))
                        .andReturn().getResponse().getRedirectedUrl();
            }
            assertThat(dernier).isEqualTo("/login?expire");
        } finally {
            admin.setDoubleAuth(false);
            utilisateurs.save(admin);
        }
    }

    @Test
    void activationDepuisLeProfil() throws Exception {
        when(mail.envoyer(anyString(), anyString(), anyString())).thenReturn(true);
        var admin = user("admin@gmail.com").roles("ADMIN");
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/compte/double-auth/activer").session(session).with(admin).with(csrf()));
        ArgumentCaptor<String> sujet = ArgumentCaptor.forClass(String.class);
        verify(mail, atLeastOnce()).envoyer(eq("admin@gmail.com"), sujet.capture(), anyString());
        var m = Pattern.compile("(\\d{6})").matcher(sujet.getValue());
        assertThat(m.find()).isTrue();
        String profil = mvc.perform(get("/dirigeant/profil").session(session).with(admin)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(profil).contains("Code envoyé à ad•••@gmail.com");
        mvc.perform(post("/compte/double-auth/confirmer").param("code", m.group(1)).session(session).with(admin).with(csrf()));
        assertThat(utilisateurs.findByEmail("admin@gmail.com").orElseThrow().isDoubleAuthActive()).isTrue();
        // Désactivation : mot de passe exigé
        mvc.perform(post("/compte/double-auth/desactiver").param("motDePasse", "faux").with(admin).with(csrf()));
        assertThat(utilisateurs.findByEmail("admin@gmail.com").orElseThrow().isDoubleAuthActive()).isTrue();
        mvc.perform(post("/compte/double-auth/desactiver").param("motDePasse", "123456").with(admin).with(csrf()));
        assertThat(utilisateurs.findByEmail("admin@gmail.com").orElseThrow().isDoubleAuthActive()).isFalse();
        // Réservé à la direction et au personnel administratif
        assertThat(mvc.perform(post("/compte/double-auth/activer").with(user("prof@etab.ci").roles("TEACHER")).with(csrf()))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void sauvegardesHorsPostgresql() throws Exception {
        assertThat(sauvegardes.getBase()).isNull();
        assertThatThrownBy(sauvegardes::sauvegarder).hasMessageContaining("PostgreSQL");
        assertThatThrownBy(() -> sauvegardes.chemin("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
        var admin = user("admin@gmail.com").roles("ADMIN");
        assertThat(mvc.perform(get("/dirigeant/sauvegardes").with(admin)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("n'est pas PostgreSQL");
        assertThat(mvc.perform(get("/dirigeant/sauvegardes/monetab-20260101-000000.dump").with(admin)).andReturn().getResponse().getStatus()).isEqualTo(404);
    }
}
