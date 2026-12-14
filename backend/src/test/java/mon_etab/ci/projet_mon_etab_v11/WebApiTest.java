package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.repository.JournalActionRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.EnvoiMail;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API de l'application Angular : session partagée, CSRF, droits, double authentification. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webapi;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired JournalActionRepository journal;
    @MockitoBean EnvoiMail mail;

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** Ouvre une session comme le ferait Angular : état, puis connexion avec le jeton CSRF reçu. */
    private MvcResult connexion(MockHttpSession s, String email, String mdp) throws Exception {
        JsonNode etat = lire(mvc.perform(get("/web-api/session").session(s)).andReturn());
        assertThat(etat.get("connecte").asBoolean()).isFalse();
        return mvc.perform(post("/web-api/session").session(s).contentType(MediaType.APPLICATION_JSON)
                .header(etat.at("/csrf/entete").asText(), etat.at("/csrf/jeton").asText())
                .content("{\"email\":\"" + email + "\",\"motDePasse\":\"" + mdp + "\"}")).andReturn();
    }

    @Test
    void sessionEtEspaceDirection() throws Exception {
        MockHttpSession s = new MockHttpSession();
        assertThat(connexion(s, "admin@gmail.com", "mauvais").getResponse().getStatus()).isEqualTo(401);

        // Sans jeton CSRF : refusé
        assertThat(mvc.perform(post("/web-api/session").session(s).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@gmail.com\",\"motDePasse\":\"123456\"}")).andReturn().getResponse().getStatus()).isEqualTo(403);

        MvcResult ok = connexion(s, "admin@gmail.com", "123456");
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        MockHttpSession session = (MockHttpSession) ok.getRequest().getSession();
        JsonNode moi = lire(ok).get("utilisateur");
        assertThat(moi.get("espace").asText()).isEqualTo("direction");
        assertThat(moi.get("admin").asBoolean()).isTrue();

        JsonNode tdb = lire(mvc.perform(get("/web-api/direction/tableau-de-bord").session(session)).andReturn());
        assertThat(tdb.get("eleves").asLong()).isPositive();
        assertThat(tdb.get("miseEnService").size()).isGreaterThanOrEqualTo(6);
        JsonNode eleves = lire(mvc.perform(get("/web-api/direction/eleves").session(session)).andReturn());
        assertThat(eleves.size()).isEqualTo(tdb.get("eleves").asInt());
        String matricule = eleves.get(0).get("nom").asText();
        assertThat(lire(mvc.perform(get("/web-api/direction/eleves").param("q", matricule).session(session)).andReturn()).size()).isPositive();
        JsonNode j = lire(mvc.perform(get("/web-api/direction/journal").session(session)).andReturn());
        assertThat(j.get("echecs24h").get("admin@gmail.com").asLong()).isEqualTo(1); // une seule ligne par échec
        assertThat(lire(mvc.perform(get("/web-api/notifications").session(session)).andReturn()).has("nonLues")).isTrue();

        // La même session ouvre aussi les pages du serveur
        assertThat(mvc.perform(get("/dirigeant/bareme").session(session)).andReturn().getResponse().getStatus()).isEqualTo(200);

        JsonNode etat = lire(mvc.perform(get("/web-api/session").session(session)).andReturn());
        mvc.perform(delete("/web-api/session").session(session).header(etat.at("/csrf/entete").asText(), etat.at("/csrf/jeton").asText()));
        assertThat(journal.findAll().stream().anyMatch(l -> "Déconnexion".equals(l.getAction()) && "admin@gmail.com".equals(l.getAuteur()))).isTrue();
    }

    @Test
    void droitsEtSessionAbsente() throws Exception {
        // Angular reçoit 401 (pas la page de connexion)
        assertThat(mvc.perform(get("/web-api/direction/tableau-de-bord")).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(get("/web-api/direction/eleves").with(user("prof@etab.ci").roles("TEACHER"))).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/direction/journal").with(user("x@etab.ci").authorities(
                () -> "ROLE_STAFF", () -> "MODULE_ELEVES"))).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/direction/eleves").with(user("x@etab.ci").authorities(
                () -> "ROLE_STAFF", () -> "MODULE_ELEVES"))).andReturn().getResponse().getStatus()).isEqualTo(200);
        // L'application Angular est servie sous /app, toutes ses routes renvoient sa page d'entrée
        assertThat(mvc.perform(get("/app/direction/eleves")).andReturn().getResponse().getForwardedUrl()).isEqualTo("/app/index.html");
        assertThat(mvc.perform(get("/app/direction/scolarite/frais/nouveau")).andReturn().getResponse().getForwardedUrl()).isEqualTo("/app/index.html");
        assertThat(mvc.perform(get("/").with(user("admin@gmail.com").roles("ADMIN"))).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/app/direction");
    }

    @Test
    void doubleAuthentificationDansAngular() throws Exception {
        when(mail.envoyer(anyString(), anyString(), anyString())).thenReturn(true);
        var admin = utilisateurs.findByEmail("admin@gmail.com").orElseThrow();
        admin.setDoubleAuth(true);
        utilisateurs.save(admin);
        try {
            MvcResult r = connexion(new MockHttpSession(), "admin@gmail.com", "123456");
            JsonNode etat = lire(r);
            assertThat(etat.get("etape").asText()).isEqualTo("CODE");
            assertThat(etat.get("utilisateur").isNull()).isTrue();
            MockHttpSession s = (MockHttpSession) r.getRequest().getSession();
            // Pas d'accès aux données tant que le code n'est pas saisi
            assertThat(mvc.perform(get("/web-api/direction/eleves").session(s)).andReturn().getResponse().getStatus()).isNotEqualTo(200);

            ArgumentCaptor<String> sujet = ArgumentCaptor.forClass(String.class);
            verify(mail, atLeastOnce()).envoyer(eq("admin@gmail.com"), sujet.capture(), anyString());
            var m = Pattern.compile("(\\d{6})").matcher(sujet.getValue());
            assertThat(m.find()).isTrue();
            String h = etat.at("/csrf/entete").asText(), t = etat.at("/csrf/jeton").asText();
            String faux = "000000".equals(m.group(1)) ? "111111" : "000000";
            MvcResult ko = mvc.perform(post("/web-api/session/code").session(s).header(h, t).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"" + faux + "\"}")).andReturn();
            assertThat(ko.getResponse().getStatus()).isEqualTo(400);
            assertThat(lire(ko).get("essaisRestants").asInt()).isEqualTo(4);
            MvcResult bon = mvc.perform(post("/web-api/session/code").session(s).header(h, t).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"" + m.group(1) + "\"}")).andReturn();
            assertThat(lire(bon).get("utilisateur").get("email").asText()).isEqualTo("admin@gmail.com");
            assertThat(mvc.perform(get("/web-api/direction/eleves").session(s)).andReturn().getResponse().getStatus()).isEqualTo(200);
        } finally {
            admin.setDoubleAuth(false);
            utilisateurs.save(admin);
        }
    }
}
