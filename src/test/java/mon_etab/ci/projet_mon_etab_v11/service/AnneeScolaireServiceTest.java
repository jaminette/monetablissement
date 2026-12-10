package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.DecisionFinAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cycle complet : préparation de l'année suivante, décisions de fin d'année, clôture et bascule des élèves. */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AnneeScolaireServiceTest {

    @Autowired AnneeScolaireService service;
    @Autowired CalendrierScolaire calendrier;
    @Autowired ClasseRepository classeRepository;
    @Autowired EleveRepository eleveRepository;

    @Test
    void clotureFaitPasserLesElevesEtChangeDAnnee() {
        var courante = service.courante().orElseThrow();
        assertThat(courante.getStatut()).isEqualTo(StatutAnnee.EN_COURS);
        assertThat(courante.getPeriodes()).hasSize(3);

        Classe sixieme = classeRepository.save(Classe.builder().nom("6e Test").build());
        Classe cinquieme = classeRepository.save(Classe.builder().nom("5e Test").build());
        Eleve admis = eleve("Awa", sixieme);
        Eleve redoublant = eleve("Koffi", sixieme);
        Eleve depart = eleve("Yao", sixieme);

        // Clôture impossible sans année suivante ni décisions
        assertThatThrownBy(service::cloturer).hasMessageContaining("Préparez");
        int r = courante.getDateDebut().getYear() + 1;
        service.preparer(r + "-" + (r + 1), courante.getDateDebut().plusYears(1), courante.getDateFin().plusYears(1), DecoupageAnnee.SEMESTRES);
        assertThatThrownBy(service::cloturer).hasMessageContaining("6e Test");

        // Une classe est obligatoire pour un élève qui reste inscrit
        assertThatThrownBy(() -> service.enregistrerDecisions(sixieme.getId(),
                Map.of(admis.getId(), DecisionFinAnnee.ADMIS, redoublant.getId(), DecisionFinAnnee.REDOUBLE, depart.getId(), DecisionFinAnnee.DEPART),
                Map.of(redoublant.getId(), sixieme.getId())))
                .hasMessageContaining("Awa");

        service.enregistrerDecisions(sixieme.getId(),
                Map.of(admis.getId(), DecisionFinAnnee.ADMIS, redoublant.getId(), DecisionFinAnnee.REDOUBLE, depart.getId(), DecisionFinAnnee.DEPART),
                Map.of(admis.getId(), cinquieme.getId(), redoublant.getId(), sixieme.getId()));

        assertThat(service.cloturer()).isEqualTo(3);

        assertThat(eleveRepository.findById(admis.getId()).orElseThrow().getClasse().getId()).isEqualTo(cinquieme.getId());
        assertThat(eleveRepository.findById(redoublant.getId()).orElseThrow().getClasse().getId()).isEqualTo(sixieme.getId());
        assertThat(eleveRepository.findById(depart.getId()).orElseThrow().getClasse()).isNull();

        // La nouvelle année est en cours, en semestres ; l'ancienne est figée
        assertThat(calendrier.getLibelleAnnee()).isEqualTo(r + "-" + (r + 1));
        assertThat(calendrier.getNombrePeriodes()).isEqualTo(2);
        assertThat(calendrier.estVerrouillee(courante.getDateDebut().plusDays(10))).isTrue();
        assertThat(service.parcours(admis.getId())).singleElement()
                .satisfies(s -> assertThat(s.getDecision()).isEqualTo(DecisionFinAnnee.ADMIS));
    }

    private Eleve eleve(String prenom, Classe classe) {
        return eleveRepository.save(Eleve.builder().nom("Test").prenom(prenom).email(prenom.toLowerCase() + "@annee.test")
                .motDePasse("x").role(UserRole.STUDENT).nationalite("CI").classe(classe).build());
    }

    @Test
    void changerDeDecoupageRepriseDesDatesSaisies() {
        var a = service.preparer("2090-2091", java.time.LocalDate.of(2090, 9, 1), java.time.LocalDate.of(2091, 7, 31),
                mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee.TRIMESTRES);
        var d = java.time.LocalDate.of(2090, 9, 1);
        service.modifier(a.getId(), d, java.time.LocalDate.of(2091, 7, 31), mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee.SEMESTRES,
                java.util.List.of(d, java.time.LocalDate.of(2091, 2, 15)),
                java.util.List.of(java.time.LocalDate.of(2091, 2, 14), java.time.LocalDate.of(2091, 7, 31)));
        var maj = service.toutes().stream().filter(x -> x.getId().equals(a.getId())).findFirst().orElseThrow();
        org.assertj.core.api.Assertions.assertThat(maj.getPeriodes()).hasSize(2);
        org.assertj.core.api.Assertions.assertThat(maj.getPeriodes().get(1).getLibelle()).isEqualTo("2e semestre");
        org.assertj.core.api.Assertions.assertThat(maj.getPeriodes().get(1).getDateDebut()).isEqualTo(java.time.LocalDate.of(2091, 2, 15));
        service.supprimerPreparation(a.getId());
    }
}
