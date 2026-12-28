package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.AdministrateurPlateforme;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.AdministrateurPlateformeRepository;
import mon_etab.ci.projet_mon_etab_v11.service.EnvoiMail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Back-office de la plateforme : création, suivi, suspension et réactivation d'un établissement. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webplateforme;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebPlateformeTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ExecutionEtablissement execution;
    @Autowired AdministrateurPlateformeRepository administrateurs;
    @Autowired PasswordEncoder encodeur;
    @MockitoBean EnvoiMail mail;

    /** Session connectée et son jeton CSRF. */
    private record Connexion(MockHttpSession session, String entete, String jeton, int statut, JsonNode corps) {
        MockHttpServletRequestBuilder avec(MockHttpServletRequestBuilder r) {
            return r.session(session).header(entete, jeton).contentType(MediaType.APPLICATION_JSON);
        }
    }

    private JsonNode lire(MvcResult r) throws Exception {
        String t = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return t.isEmpty() ? json.nullNode() : json.readTree(t);
    }

    private Connexion connexion(String email, String mdp) throws Exception {
        MockHttpSession s = new MockHttpSession();
        JsonNode etat = lire(mvc.perform(get("/web-api/session").session(s)).andReturn());
        String entete = etat.at("/csrf/entete").asText(), jeton = etat.at("/csrf/jeton").asText();
        MvcResult r = mvc.perform(post("/web-api/session").session(s).contentType(MediaType.APPLICATION_JSON).header(entete, jeton)
                .content(json.writeValueAsString(java.util.Map.of("email", email, "motDePasse", mdp)))).andReturn();
        MockHttpSession apres = (MockHttpSession) r.getRequest().getSession();
        JsonNode etat2 = lire(mvc.perform(get("/web-api/session").session(apres)).andReturn());
        return new Connexion(apres, etat2.at("/csrf/entete").asText(), etat2.at("/csrf/jeton").asText(), r.getResponse().getStatus(), lire(r));
    }

    private Connexion plateforme() throws Exception {
        execution.enPlateforme(() -> administrateurs.findByEmail("plateforme@smart-academy.ci").orElseGet(() ->
                administrateurs.save(AdministrateurPlateforme.builder().nom("").prenom("Plateforme").email("plateforme@smart-academy.ci")
                        .motDePasse(encodeur.encode("Plateforme-2026!")).role(UserRole.SUPER_ADMIN).build())));
        Connexion c = connexion("plateforme@smart-academy.ci", "Plateforme-2026!");
        assertThat(c.statut()).isEqualTo(200);
        return c;
    }

    @Test
    void cycleDeVieDUnEtablissement() throws Exception {
        Connexion p = plateforme();
        JsonNode avant = lire(mvc.perform(get("/web-api/plateforme/synthese").session(p.session())).andReturn());
        assertThat(avant.get("etablissements").asInt()).isEqualTo(1);
        assertThat(avant.at("/liste/0/eleves").asLong()).isPositive(); // données de démo de l'établissement n° 1

        // Création : établissement + compte du chef d'établissement, mot de passe provisoire renvoyé une fois
        String saisie = """
                {"nom":"Lycée Moderne de Cocody","ville":"Abidjan","type":"SECONDAIRE",
                 "dirigeantPrenom":"Awa","dirigeantNom":"Koné","dirigeantEmail":"Direction@Lmc.ci"}""";
        MvcResult cree = mvc.perform(p.avec(post("/web-api/plateforme/etablissements")).content(saisie)).andReturn();
        assertThat(cree.getResponse().getStatus()).as(cree.getResponse().getContentAsString()).isEqualTo(201);
        JsonNode c = lire(cree);
        long id = c.at("/etablissement/id").asLong();
        assertThat(c.at("/etablissement/code").asText()).isEqualTo("lycee-moderne-de-cocody");
        assertThat(c.at("/dirigeant/email").asText()).isEqualTo("direction@lmc.ci");
        String mdp = c.at("/dirigeant/motDePasse").asText();

        // Le même e-mail ne peut pas servir deux fois, même dans un autre établissement
        MvcResult doublon = mvc.perform(p.avec(post("/web-api/plateforme/etablissements"))
                .content(saisie.replace("Lycée Moderne de Cocody", "Autre école"))).andReturn();
        assertThat(doublon.getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(mvc.perform(get("/web-api/plateforme/synthese").session(p.session())).andReturn()).get("etablissements").asInt()).isEqualTo(2);

        // Le chef d'établissement se connecte : son établissement, vide, porte le nom choisi
        Connexion d = connexion("direction@lmc.ci", mdp);
        assertThat(d.statut()).isEqualTo(200);
        assertThat(d.corps().get("nomEtablissement").asText()).isEqualTo("Lycée Moderne de Cocody");
        assertThat(lire(mvc.perform(get("/web-api/direction/eleves").session(d.session())).andReturn()).size()).isZero();
        // … et n'atteint pas le back-office
        assertThat(mvc.perform(get("/web-api/plateforme/synthese").session(d.session())).andReturn().getResponse().getStatus()).isEqualTo(403);

        // Fiche : un compte de direction
        JsonNode detail = lire(mvc.perform(get("/web-api/plateforme/etablissements/" + id).session(p.session())).andReturn());
        assertThat(detail.get("direction").size()).isEqualTo(1);

        // Suspension : la session ouverte est fermée, la connexion refusée avec un message clair
        MvcResult suspendu = mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + id + "/suspendre")).content("{\"motif\":\"Impayé\"}")).andReturn();
        assertThat(lire(suspendu).get("statut").asText()).isEqualTo("SUSPENDU");
        assertThat(mvc.perform(get("/web-api/direction/eleves").session(d.session())).andReturn().getResponse().getStatus()).isEqualTo(401);
        Connexion refus = connexion("direction@lmc.ci", mdp);
        assertThat(refus.statut()).isEqualTo(401);
        assertThat(refus.corps().get("message").asText()).contains("suspendu");
        // L'établissement n° 1 n'est pas touché
        assertThat(connexion("admin@gmail.com", "123456").statut()).isEqualTo(200);

        // Réactivation, puis nouveau mot de passe provisoire pour l'assistance
        mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + id + "/reactiver"))).andReturn();
        assertThat(connexion("direction@lmc.ci", mdp).statut()).isEqualTo(200);
        long compte = detail.at("/direction/0/id").asLong();
        JsonNode nouveau = lire(mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + id + "/direction/" + compte + "/mot-de-passe"))).andReturn());
        assertThat(connexion("direction@lmc.ci", mdp).statut()).isEqualTo(401);
        assertThat(connexion("direction@lmc.ci", nouveau.get("motDePasse").asText()).statut()).isEqualTo(200);

        // Modification de l'identité
        MvcResult modif = mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + id))
                .content("{\"nom\":\"Lycée Moderne Cocody\",\"code\":\"lmc\",\"ville\":\"Abidjan\"}")).andReturn();
        assertThat(lire(modif).get("code").asText()).isEqualTo("lmc");
        MvcResult codeInvalide = mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + id)).content("{\"nom\":\"X\",\"code\":\"Pas Bon\"}")).andReturn();
        assertThat(codeInvalide.getResponse().getStatus()).isEqualTo(400);
    }
}
