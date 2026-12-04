package mon_etab.ci.projet_mon_etab_v11;

import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Rend chaque page de chaque espace avec les données de démonstration et vérifie qu'elle
 * s'affiche entièrement (aucune erreur de gabarit). Le HTML est conservé dans target/rendu/.
 */
@SpringBootTest(properties = "app.demo-data.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PagesRenduTest {

    @Autowired MockMvc mvc;
    @Autowired EleveRepository eleveRepository;
    @Autowired mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametresService;

    @org.junit.jupiter.api.BeforeEach
    void etablissementConfigure() {
        var p = parametresService.get();
        p.setNom("Lycée de test");
        parametresService.enregistrer(p);
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "admin@gmail.com, ADMIN, /",
            "prof@etab.ci, TEACHER, /",
            "parent@etab.ci, PARENT, /",
            "eleve@etab.ci, STUDENT, /",
            "admin@gmail.com, ADMIN, /dirigeant/eleves/{enfant}/carte",
            "admin@gmail.com, ADMIN, /dirigeant/classes/{classe}/cartes",
            "eleve@etab.ci, STUDENT, /eleve/carte",
            "parent@etab.ci, PARENT, /parent/cartes",
            "admin@gmail.com, ADMIN, /dirigeant/dashboard",
            "admin@gmail.com, ADMIN, /dirigeant/eleves",
            "admin@gmail.com, ADMIN, /dirigeant/eleves/nouveau",
            "admin@gmail.com, ADMIN, /dirigeant/enseignants",
            "admin@gmail.com, ADMIN, /dirigeant/enseignants/nouveau",
            "admin@gmail.com, ADMIN, /dirigeant/parents",
            "admin@gmail.com, ADMIN, /dirigeant/classes",
            "admin@gmail.com, ADMIN, /dirigeant/filieres",
            "admin@gmail.com, ADMIN, /dirigeant/filieres/nouvelle",
            "admin@gmail.com, ADMIN, /dirigeant/classes/nouvelle",
            "admin@gmail.com, ADMIN, /dirigeant/matieres",
            "admin@gmail.com, ADMIN, /dirigeant/matieres/nouvelle",
            "admin@gmail.com, ADMIN, /dirigeant/cours",
            "admin@gmail.com, ADMIN, /dirigeant/cours/nouveau",
            "admin@gmail.com, ADMIN, /dirigeant/cours/emploi-du-temps",
            "admin@gmail.com, ADMIN, /dirigeant/inscriptions",
            "admin@gmail.com, ADMIN, /dirigeant/statistiques",
            "admin@gmail.com, ADMIN, /dirigeant/parametres",
            "admin@gmail.com, ADMIN, /dirigeant/profil",
            "prof@etab.ci, TEACHER, /enseignant/dashboard",
            "prof@etab.ci, TEACHER, /enseignant/classes",
            "prof@etab.ci, TEACHER, /enseignant/appel",
            "prof@etab.ci, TEACHER, /enseignant/notes",
            "prof@etab.ci, TEACHER, /enseignant/absences",
            "prof@etab.ci, TEACHER, /enseignant/emploi-du-temps",
            "prof@etab.ci, TEACHER, /enseignant/profil",
            "parent@etab.ci, PARENT, /parent/dashboard",
            "parent@etab.ci, PARENT, /parent/enfants",
            "parent@etab.ci, PARENT, /parent/enfant/{enfant}/notes",
            "parent@etab.ci, PARENT, /parent/enfant/{enfant}/absences",
            "parent@etab.ci, PARENT, /parent/enfant/{enfant}/emploi-du-temps",
            "parent@etab.ci, PARENT, /parent/messages",
            "parent@etab.ci, PARENT, /parent/rendez-vous",
            "parent@etab.ci, PARENT, /parent/profil",
            "parent@etab.ci, PARENT, /parent/banque",
            "eleve@etab.ci, STUDENT, /eleve/banque",
            "prof@etab.ci, TEACHER, /enseignant/banque",
            "eleve@etab.ci, STUDENT, /eleve/dashboard",
            "eleve@etab.ci, STUDENT, /eleve/notes",
            "eleve@etab.ci, STUDENT, /eleve/absences",
            "eleve@etab.ci, STUDENT, /eleve/emploi-du-temps",
            "eleve@etab.ci, STUDENT, /eleve/profil",
    })
    void pageAfficheeSansErreur(String email, String role, String chemin) throws Exception {
        var eleveDemo = eleveRepository.findByEmail("eleve@etab.ci").orElseThrow();
        String url = chemin.replace("{enfant}", String.valueOf(eleveDemo.getId()))
                .replace("{classe}", String.valueOf(eleveDemo.getClasse().getId()));
        MvcResult res = mvc.perform(get(url).with(user(email).roles(role))).andReturn();
        String html = res.getResponse().getContentAsString(StandardCharsets.UTF_8);

        Path sortie = Path.of("target", "rendu", (url.length() > 1 ? url.substring(1).replace('/', '_') : "accueil-" + role) + ".html");
        Files.createDirectories(sortie.getParent());
        Files.writeString(sortie, html, StandardCharsets.UTF_8);

        assertThat(res.getResponse().getStatus()).as(url).isEqualTo(200);
        assertThat(html).as(url + " rendu complet").contains("</html>").containsAnyOf("mt-appbar", "mt-acc-bandeau");
    }
}
