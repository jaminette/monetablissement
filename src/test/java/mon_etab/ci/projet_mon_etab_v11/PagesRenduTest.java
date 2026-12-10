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
        if (scolarite.frais().isEmpty()) { // frais en tranches, dont une échue, et un paiement
            var debut = scolarite.annee().getDateDebut();
            scolarite.enregistrerFrais(null, "Scolarité", mon_etab.ci.projet_mon_etab_v11.enums.TypeFrais.SCOLARITE, null, true, java.util.List.of(
                    new mon_etab.ci.projet_mon_etab_v11.service.ScolariteService.Tranche(null, 60000, debut.plusDays(30)),
                    new mon_etab.ci.projet_mon_etab_v11.service.ScolariteService.Tranche(null, 60000, java.time.LocalDate.now().plusMonths(2))));
            var eleve = eleveRepository.findByEmail("eleve@etab.ci").orElseThrow();
            paiementDemo = scolarite.encaisser(eleve.getId(), 25000, mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement.MOBILE_MONEY,
                    "MM-123", null, "Parent", "admin@gmail.com").getId();
            // Cahier de textes et incident traité, pour remplir les pages de vie scolaire
            VieScolaireParcoursTest.coursDemo(coursRepository, matiereRepository, enseignantRepository.findByEmail("prof@etab.ci").orElseThrow(), eleve.getClasse());
            for (var ens : enseignantRepository.findAll()) {
                var e = vie.enseignements(ens).stream().filter(x -> x.classeId().equals(eleve.getClasse().getId())).findFirst();
                if (e.isPresent()) {
                    var auj = java.time.LocalDate.now();
                    vie.enregistrerSeance(ens, null, e.get().classeId(), e.get().matiereId(), auj, "Leçon : les fractions", "Exercices 1 à 5 p. 42", auj.plusDays(2));
                    var i = vie.signaler(eleve.getId(), auj, mon_etab.ci.projet_mon_etab_v11.enums.NatureIncident.TELEPHONE, "Téléphone en classe", null, null);
                    vie.traiter(i.getId(), mon_etab.ci.projet_mon_etab_v11.enums.Sanction.AVERTISSEMENT, null, "admin@gmail.com");
                    vie.signaler(eleve.getId(), auj, mon_etab.ci.projet_mon_etab_v11.enums.NatureIncident.COMPORTEMENT, "Bavardages", null, null);
                    break;
                }
            }
        }
    }

    @Autowired mon_etab.ci.projet_mon_etab_v11.service.ScolariteService scolarite;
    static Long paiementDemo;
    @Autowired mon_etab.ci.projet_mon_etab_v11.service.VieScolaireService vie;
    @Autowired mon_etab.ci.projet_mon_etab_v11.repository.CoursRepository coursRepository;
    @Autowired mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository matiereRepository;
    @Autowired mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository enseignantRepository;

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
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
            "admin@gmail.com, ADMIN, /dirigeant/annees",
            "admin@gmail.com, ADMIN, /dirigeant/bulletins",
            "admin@gmail.com, ADMIN, /dirigeant/scolarite",
            "admin@gmail.com, ADMIN, /dirigeant/scolarite?filtre=retard",
            "admin@gmail.com, ADMIN, /dirigeant/scolarite/frais",
            "admin@gmail.com, ADMIN, /dirigeant/scolarite/frais/nouveau",
            "admin@gmail.com, ADMIN, /dirigeant/scolarite/eleves/{enfant}",
            "admin@gmail.com, ADMIN, /dirigeant/scolarite/journal",
            "parent@etab.ci, PARENT, /parent/scolarite",
            "admin@gmail.com, ADMIN, /notifications",
            "prof@etab.ci, TEACHER, /notifications",
            "parent@etab.ci, PARENT, /notifications",
            "eleve@etab.ci, STUDENT, /notifications",
            "parent@etab.ci, PARENT, /notifications/panneau",
            "admin@gmail.com, ADMIN, /notifications/panneau",
            "admin@gmail.com, ADMIN, /dirigeant/discipline",
            "admin@gmail.com, ADMIN, /dirigeant/bareme",
            "admin@gmail.com, ADMIN, /dirigeant/personnel",
            "admin@gmail.com, ADMIN, /dirigeant/journal",
            "admin@gmail.com, ADMIN, /dirigeant/sauvegardes",
            "admin@gmail.com, ADMIN, /dirigeant/profil",
            "admin@gmail.com, ADMIN, /dirigeant/vacations",
            "prof@etab.ci, TEACHER, /enseignant/vacations",
            "admin@gmail.com, ADMIN, /dirigeant/classes/{classe}/ues",
            "admin@gmail.com, ADMIN, /dirigeant/cahier?classe={classe}",
            "admin@gmail.com, ADMIN, /dirigeant/conseil?classe={classe}",
            "prof@etab.ci, TEACHER, /enseignant/cahier",
            "prof@etab.ci, TEACHER, /enseignant/discipline",
            "parent@etab.ci, PARENT, /parent/vie-scolaire",
            "eleve@etab.ci, STUDENT, /eleve/vie-scolaire",
            "admin@gmail.com, ADMIN, /dirigeant/annees/passage/{classe}",
            "admin@gmail.com, ADMIN, /dirigeant/eleves/{enfant}/modifier",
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
                .replace("{classe}", String.valueOf(eleveDemo.getClasse().getId()))
                .replace("{paiement}", String.valueOf(paiementDemo));
        MvcResult res = mvc.perform(get(url).with(user(email).roles(role))).andReturn();
        String html = res.getResponse().getContentAsString(StandardCharsets.UTF_8);

        Path sortie = Path.of("target", "rendu", (url.length() > 1 ? url.substring(1).replace('/', '_').replace('?', '_').replace('=', '-') : "accueil-" + role) + ".html");
        Files.createDirectories(sortie.getParent());
        Files.writeString(sortie, html, StandardCharsets.UTF_8);

        assertThat(res.getResponse().getStatus()).as(url).isEqualTo(200);
        if (url.endsWith("/panneau")) {
            // Morceau de page chargé par la cloche
            assertThat(html).as(url).contains("mt-notif-c").contains("Tout").doesNotContain("</html>");
        } else {
            assertThat(html).as(url + " rendu complet").contains("</html>").contains("mt-side");
        }
    }

    @org.junit.jupiter.api.Test
    void recuEtAvisDeRelanceEnPdf() throws Exception {
        var eleve = eleveRepository.findByEmail("eleve@etab.ci").orElseThrow();
        for (String[] doc : new String[][]{
                {"/dirigeant/scolarite/paiements/" + paiementDemo + "/recu", "admin@gmail.com", "ADMIN", "recu.pdf"},
                {"/dirigeant/scolarite/relances/avis?eleve=" + eleve.getId(), "admin@gmail.com", "ADMIN", "avis-relance.pdf"},
                {"/parent/scolarite/paiements/" + paiementDemo + "/recu", "parent@etab.ci", "PARENT", "recu-parent.pdf"}}) {
            MvcResult res = mvc.perform(get(doc[0]).with(user(doc[1]).roles(doc[2]))).andReturn();
            assertThat(res.getResponse().getStatus()).as(doc[0]).isEqualTo(200);
            byte[] pdf = res.getResponse().getContentAsByteArray();
            assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
            Files.write(Path.of("target", "rendu", doc[3]), pdf);
        }
        // Un autre parent ne voit pas le reçu
        assertThat(mvc.perform(get("/parent/scolarite/paiements/" + paiementDemo + "/recu").with(user("inconnu@etab.ci").roles("PARENT")))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
    }
}
