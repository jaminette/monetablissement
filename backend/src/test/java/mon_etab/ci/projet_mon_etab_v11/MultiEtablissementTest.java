package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.AdministrateurPlateforme;
import mon_etab.ci.projet_mon_etab_v11.entity.Dirigeant;
import mon_etab.ci.projet_mon_etab_v11.entity.Etablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutEtablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.AdministrateurPlateformeRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.DirigeantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EtablissementRepository;
import mon_etab.ci.projet_mon_etab_v11.service.EnvoiMail;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Multi-établissements : chaque établissement ne voit que ses données ; la plateforme reste à part. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:multietab;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MultiEtablissementTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ExecutionEtablissement execution;
    @Autowired EtablissementRepository etablissements;
    @Autowired DirigeantRepository dirigeants;
    @Autowired AdministrateurPlateformeRepository administrateurs;
    @Autowired EleveRepository eleves;
    @Autowired ParametresService parametres;
    @Autowired PasswordEncoder encodeur;
    @MockitoBean EnvoiMail mail;

    private JsonNode lire(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private MvcResult connexion(String email, String mdp) throws Exception {
        MockHttpSession s = new MockHttpSession();
        JsonNode etat = lire(mvc.perform(get("/web-api/session").session(s)).andReturn());
        return mvc.perform(post("/web-api/session").session(s).contentType(MediaType.APPLICATION_JSON)
                .header(etat.at("/csrf/entete").asText(), etat.at("/csrf/jeton").asText())
                .content("{\"email\":\"" + email + "\",\"motDePasse\":\"" + mdp + "\"}")).andReturn();
    }

    private static MockHttpSession session(MvcResult connexion) {
        return (MockHttpSession) connexion.getRequest().getSession();
    }

    /** Crée un établissement et son dirigeant ; renvoie l'identifiant de l'établissement. */
    private Long nouvelEtablissement(String code, String email) {
        Long id = execution.enPlateforme(() -> etablissements.save(Etablissement.builder().nom("École " + code).code(code).build()).getId());
        execution.executer(id, () -> {
            dirigeants.save(Dirigeant.builder().nom("Directeur").prenom(code).email(email)
                    .motDePasse(encodeur.encode("MotDePasse-2026")).role(UserRole.ADMIN).build());
            var p = parametres.get();
            p.setNom("École " + code);
            parametres.enregistrer(p);
        });
        return id;
    }

    @Test
    void lesDonneesExistantesSontALetablissementUn() {
        assertThat(etablissements.findById(EtablissementCourant.DEFAUT)).isPresent();
        Long eleve = execution.executer(EtablissementCourant.DEFAUT, () -> eleves.findAll().get(0).getId());
        assertThat(execution.executer(EtablissementCourant.DEFAUT, () -> eleves.findById(eleve))).isPresent();
    }

    @Test
    void unEtablissementNeVoitQueSesDonnees() throws Exception {
        Long deux = nouvelEtablissement("ecole-b", "direction@ecole-b.ci");
        assertThat(deux).isGreaterThan(EtablissementCourant.DEFAUT);

        // Le nouvel établissement ne voit pas les élèves de l'établissement n° 1, même par identifiant
        Long eleveDuPremier = execution.executer(EtablissementCourant.DEFAUT, () -> eleves.findAll().get(0).getId());
        assertThat(execution.executer(deux, () -> eleves.findAll())).isEmpty();
        assertThat(execution.executer(deux, () -> eleves.findById(eleveDuPremier))).isEmpty();
        // La plateforme voit tout
        assertThat(execution.enPlateforme(() -> eleves.findById(eleveDuPremier))).isPresent();

        // Par l'application : chaque direction voit son établissement
        MvcResult b = connexion("direction@ecole-b.ci", "MotDePasse-2026");
        assertThat(b.getResponse().getStatus()).isEqualTo(200);
        assertThat(lire(mvc.perform(get("/web-api/direction/eleves").session(session(b))).andReturn()).size()).isZero();
        assertThat(mvc.perform(get("/web-api/direction/eleves/" + eleveDuPremier).session(session(b))).andReturn().getResponse().getStatus())
                .isNotEqualTo(200);

        MvcResult a = connexion("admin@gmail.com", "123456");
        assertThat(lire(mvc.perform(get("/web-api/direction/eleves").session(session(a))).andReturn()).size()).isPositive();

        // Paramètres propres à chaque établissement
        assertThat(execution.executer(deux, () -> parametres.nomEtablissement())).isEqualTo("École ecole-b");
        assertThat(execution.executer(EtablissementCourant.DEFAUT, () -> parametres.nomEtablissement())).isNotEqualTo("École ecole-b");

        // Plusieurs établissements : les sauvegardes (toute la base) ne sont plus ouvertes à la direction
        assertThat(mvc.perform(get("/web-api/direction/sauvegardes").session(session(a))).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void unEtablissementSuspenduNePeutPlusSeConnecter() throws Exception {
        Long id = nouvelEtablissement("ecole-c", "direction@ecole-c.ci");
        assertThat(connexion("direction@ecole-c.ci", "MotDePasse-2026").getResponse().getStatus()).isEqualTo(200);
        execution.enPlateforme(() -> {
            Etablissement e = etablissements.findById(id).orElseThrow();
            e.setStatut(StatutEtablissement.SUSPENDU);
            return etablissements.save(e);
        });
        assertThat(connexion("direction@ecole-c.ci", "MotDePasse-2026").getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void laPlateformeNentrePasDansLesEtablissements() throws Exception {
        execution.enPlateforme(() -> administrateurs.save(AdministrateurPlateforme.builder().nom("").prenom("Plateforme")
                .email("plateforme@smart-academy.ci").motDePasse(encodeur.encode("Plateforme-2026!")).role(UserRole.SUPER_ADMIN).build()));
        MvcResult p = connexion("plateforme@smart-academy.ci", "Plateforme-2026!");
        assertThat(p.getResponse().getStatus()).isEqualTo(200);
        assertThat(lire(p).at("/utilisateur/espace").asText()).isEqualTo("plateforme");
        assertThat(mvc.perform(get("/web-api/direction/eleves").session(session(p))).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/parent/enfants").session(session(p))).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/session").session(session(p))).andReturn().getResponse().getStatus()).isEqualTo(200);
        // Un dirigeant n'atteint pas le back-office
        MvcResult a = connexion("admin@gmail.com", "123456");
        assertThat(mvc.perform(get("/web-api/plateforme/etablissements").session(session(a))).andReturn().getResponse().getStatus()).isEqualTo(403);
    }
}
