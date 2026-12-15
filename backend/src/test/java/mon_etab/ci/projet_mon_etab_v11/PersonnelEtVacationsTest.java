package mon_etab.ci.projet_mon_etab_v11;

import mon_etab.ci.projet_mon_etab_v11.entity.Cours;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.enums.FonctionPersonnel;
import mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutVacation;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import mon_etab.ci.projet_mon_etab_v11.service.impl.CustomUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Personnel administratif (droits par domaine, compte désactivé) et vacations (relevé, validation, paiement). */
// Base H2 à part : ne partage pas le contexte (ni la base) des autres tests, qu'un @DirtiesContext pourrait vider
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:personnel;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PersonnelEtVacationsTest {

    @Autowired MockMvc mvc;
    @Autowired PersonnelService personnel;
    @Autowired CustomUserDetailsService comptes;
    @Autowired PasswordEncoder encodeur;
    @Autowired VacationService vacations;
    @Autowired NotificationService notifications;
    @Autowired EnseignantRepository enseignantRepository;
    @Autowired CoursRepository coursRepository;
    @Autowired EleveRepository eleveRepository;
    @Autowired MatiereRepository matiereRepository;

    private int statut(String url, org.springframework.security.core.userdetails.UserDetails u) throws Exception {
        return mvc.perform(get(url).with(user(u))).andReturn().getResponse().getStatus();
    }

    @Test
    void econome_naccedeQuAuxFinances() throws Exception {
        var c = personnel.creer("Aya", "Traoré", "econome@test.ci", "0700000000", FonctionPersonnel.ECONOME, null);
        assertThat(c.personnel().getModules()).containsExactly(ModuleAcces.FINANCES); // accès par défaut de la fonction
        assertThat(encodeur.matches(c.motDePasse(), c.personnel().getMotDePasse())).isTrue();

        var u = comptes.loadUserByUsername("econome@test.ci");
        assertThat(u.getAuthorities()).extracting(Object::toString).containsExactlyInAnyOrder("ROLE_STAFF", "MODULE_FINANCES");
        assertThat(statut("/dirigeant/scolarite", u)).isEqualTo(200);
        assertThat(statut("/dirigeant/scolarite/journal", u)).isEqualTo(200);
        assertThat(statut("/dirigeant/eleves", u)).isEqualTo(403);
        assertThat(statut("/dirigeant/bulletins", u)).isEqualTo(403);
        assertThat(statut("/dirigeant/parametres", u)).isEqualTo(403);
        assertThat(statut("/dirigeant/personnel", u)).isEqualTo(403);
        assertThat(statut("/dirigeant/profil", u)).isEqualTo(200);

        // Une fois connecté, « / » mène directement à son premier domaine
        assertThat(mvc.perform(get("/").with(user(u))).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/dirigeant/scolarite");
        assertThat(mvc.perform(get("/").with(user(comptes.loadUserByUsername("admin@gmail.com")))).andReturn().getResponse().getRedirectedUrl())
                .isEqualTo("/app/direction");
        String page = mvc.perform(get("/dirigeant/scolarite").with(user(u))).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(page).contains("Espace Administration").contains("href=\"/app/direction/scolarite\"").doesNotContain("href=\"/dirigeant/eleves\"").doesNotContain("href=\"/app/direction/parametres\"");

        // Nouveaux domaines, puis désactivation du compte
        personnel.modifier(c.personnel().getId(), FonctionPersonnel.ECONOME, Set.of(ModuleAcces.FINANCES, ModuleAcces.ELEVES), true);
        var u2 = comptes.loadUserByUsername("econome@test.ci");
        assertThat(statut("/dirigeant/eleves", u2)).isEqualTo(200);
        personnel.modifier(c.personnel().getId(), FonctionPersonnel.ECONOME, Set.of(), false);
        assertThat(comptes.loadUserByUsername("econome@test.ci").isEnabled()).isFalse();

        assertThatThrownBy(() -> personnel.creer("X", "Y", "econome@test.ci", null, FonctionPersonnel.AUTRE, null))
                .hasMessageContaining("existe déjà");
        String nouveau = personnel.reinitialiser(c.personnel().getId());
        assertThat(nouveau).hasSize(10);
    }

    @Test
    void vitrineAvantConnexion() throws Exception {
        var r = mvc.perform(get("/")).andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        String html = r.getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("5 rôles, un espace adapté à chacun").contains("Se connecter").contains("Personnel administratif")
                .contains("50 modules disponibles").contains("data-role=\"direction\"").doesNotContain("mt-side-nav");
        java.nio.file.Files.writeString(java.nio.file.Path.of("target", "rendu", "vitrine.html"), html, StandardCharsets.UTF_8);
        // Les espaces restent protégés
        assertThat(mvc.perform(get("/dirigeant/eleves")).andReturn().getResponse().getStatus()).isEqualTo(302);
    }

    @Test
    void cycleDesVacations() {
        Enseignant prof = enseignantRepository.save(Enseignant.builder().nom("Bamba").prenom("Issa").email("vacataire@test.ci")
                .motDePasse("x").role(UserRole.TEACHER).build());
        var classe = eleveRepository.findByEmail("eleve@etab.ci").orElseThrow().getClasse();
        var matiere = matiereRepository.findAll().stream().findFirst().orElseGet(() ->
                matiereRepository.save(mon_etab.ci.projet_mon_etab_v11.entity.Matiere.builder().nom("Physique").build()));
        coursRepository.save(Cours.builder().enseignant(prof).classe(classe).matiere(matiere).jour(DayOfWeek.MONDAY)
                .heureDebut(LocalTime.of(10, 0)).dureeEnMinutes(90).salle("B2").build());

        assertThatThrownBy(() -> vacations.definirStatut(prof.getId(), true, null)).hasMessageContaining("taux");
        vacations.definirStatut(prof.getId(), true, 6000L);

        YearMonth novembre = YearMonth.of(2026, 11); // lundis : 2, 9, 16, 23, 30
        assertThat(vacations.generer(novembre)).isGreaterThanOrEqualTo(5);
        assertThat(vacations.generer(novembre)).isZero(); // pas de doublon
        var lignes = vacations.lignes(prof.getId(), novembre);
        assertThat(lignes).hasSize(5).allMatch(h -> h.getStatut() == StatutVacation.A_VALIDER && h.getMinutes() == 90);

        vacations.supprimer(lignes.get(0).getId()); // séance non effectuée
        assertThat(vacations.etat(prof.getId(), novembre).montantAValider()).isEqualTo(36_000); // 4 × 1 h 30 × 6 000

        assertThat(vacations.valider(prof.getId(), novembre, "admin@gmail.com")).isEqualTo(4);
        vacations.definirStatut(prof.getId(), true, 8000L); // le montant validé reste figé
        assertThat(vacations.etat(prof.getId(), novembre).montantValide()).isEqualTo(36_000);
        var valide = vacations.lignes(prof.getId(), novembre).get(0);
        assertThatThrownBy(() -> vacations.supprimer(valide.getId())).isInstanceOf(IllegalStateException.class);

        assertThat(vacations.payer(prof.getId(), novembre, "VIR-1126")).isEqualTo(36_000);
        var etat = vacations.etat(prof.getId(), novembre);
        assertThat(etat.montantPaye()).isEqualTo(36_000);
        assertThat(etat.montantValide()).isZero();
        assertThat(notifications.recentes(prof.getId(), 5)).anyMatch(n -> n.getTitre().contains("36 000"));
        assertThatThrownBy(() -> vacations.payer(prof.getId(), novembre, null)).hasMessageContaining("Aucune séance validée");

        assertThatThrownBy(() -> vacations.ajouter(prof.getId(), java.time.LocalDate.now().plusDays(3), null, null, 60, null))
                .hasMessageContaining("passée");
    }
}
