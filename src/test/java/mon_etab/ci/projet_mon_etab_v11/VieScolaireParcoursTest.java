package mon_etab.ci.projet_mon_etab_v11;

import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.Notification;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Parcours complet : devoir, incident et sanction, conseil de classe, absence, paiement → notifications et bulletin. */
@SpringBootTest(properties = "app.demo-data.enabled=true")
@ActiveProfiles("test")
class VieScolaireParcoursTest {

    @Autowired VieScolaireService vie;
    @Autowired ConseilClasseService conseils;
    @Autowired NotificationService notifications;
    @Autowired BulletinService bulletins;
    @Autowired ScolariteService scolarite;
    @Autowired mon_etab.ci.projet_mon_etab_v11.service.inter.AbsenceService absences;
    @Autowired EleveRepository eleveRepository;
    @Autowired EnseignantRepository enseignantRepository;
    @Autowired UtilisateurRepository utilisateurRepository;
    @Autowired CalendrierScolaire calendrier;
    @Autowired mon_etab.ci.projet_mon_etab_v11.repository.CoursRepository coursRepository;
    @Autowired mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository matiereRepository;

    private List<Notification> de(Long id) {
        return notifications.recentes(id, 200);
    }

    private boolean recu(Long id, TypeNotification type) {
        return de(id).stream().anyMatch(n -> n.getType() == type);
    }

    @Test
    void parcoursCompletDeLaVieScolaire() {
        Eleve jean = eleveRepository.findByEmail("eleve@etab.ci").orElseThrow();
        Long parentId = jean.getParent().getId();
        Long classeId = jean.getClasse().getId();

        // 1. Un enseignant de la classe donne un devoir : les élèves sont prévenus
        coursDemo(coursRepository, matiereRepository, enseignantRepository.findByEmail("prof@etab.ci").orElseThrow(), jean.getClasse());
        Enseignant prof = null;
        VieScolaireService.Enseignement ens = null;
        for (Enseignant e : enseignantRepository.findAll()) {
            var trouve = vie.enseignements(e).stream().filter(x -> x.classeId().equals(classeId)).findFirst();
            if (trouve.isPresent()) {
                prof = e;
                ens = trouve.get();
                break;
            }
        }
        assertThat(ens).as("un enseignant de la classe de démonstration").isNotNull();
        LocalDate auj = LocalDate.now();
        vie.enregistrerSeance(prof, null, ens.classeId(), ens.matiereId(), auj, "Leçon 4 : fractions", "Exercices 1 à 5 p. 42", auj.plusDays(2));
        assertThat(vie.aFaire(classeId)).anyMatch(s -> s.getTravail().contains("p. 42"));
        assertThat(recu(jean.getId(), TypeNotification.DEVOIR)).isTrue();
        // … mais pas dans une classe qu'il n'a pas
        Enseignant p = prof;
        Long cid = ens.classeId();
        assertThatThrownBy(() -> vie.enregistrerSeance(p, null, cid, -1L, auj, "x", null, null))
                .isInstanceOf(IllegalArgumentException.class);

        // 2. Incident signalé par l'enseignant → direction prévenue ; sanction → famille prévenue
        var signaleur = utilisateurRepository.findByEmail(prof.getEmail()).orElseThrow();
        var incident = vie.signaler(jean.getId(), auj, NatureIncident.COMPORTEMENT, "Bavardages répétés", signaleur, null);
        Long adminId = utilisateurRepository.findByEmail("admin@gmail.com").orElseThrow().getId();
        assertThat(recu(adminId, TypeNotification.DISCIPLINE)).isTrue();
        assertThat(vie.aTraiter()).anyMatch(i -> i.getId().equals(incident.getId()));
        vie.traiter(incident.getId(), Sanction.AVERTISSEMENT, null, "admin@gmail.com");
        assertThat(recu(parentId, TypeNotification.DISCIPLINE)).isTrue();

        // 3. Conseil de classe : l'avertissement de conduite est proposé, la décision va sur le bulletin
        Trimestre periode = calendrier.trimestreCourant();
        var conseil = conseils.conseil(classeId, periode);
        var ligne = conseil.lignes().stream().filter(l -> l.eleveId().equals(jean.getId())).findFirst().orElseThrow();
        assertThat(ligne.proposee()).isEqualTo(Distinction.AVERTISSEMENT_CONDUITE);
        conseils.enregistrer(classeId, periode, Map.of(jean.getId(), Distinction.ENCOURAGEMENTS),
                Map.of(jean.getId(), "Bon trimestre, attention au bavardage."));
        var bulletin = bulletins.bulletin(jean.getId(), periode);
        assertThat(bulletin.mention()).isEqualTo("Encouragements");
        assertThat(bulletin.appreciation()).isEqualTo("Bon trimestre, attention au bavardage.");

        // 4. Absence → parent prévenu
        absences.marquerAbsence(jean.getId(), "UNJUSTIFIED", null, null, null);
        assertThat(de(parentId)).anyMatch(n -> n.getType() == TypeNotification.ABSENCE && n.getTitre().contains(jean.getPrenom()));

        // 5. Paiement → parent prévenu ; ouvrir la notification la marque lue et renvoie son lien
        if (scolarite.frais().isEmpty()) {
            scolarite.enregistrerFrais(null, "Scolarité", TypeFrais.SCOLARITE, null, true,
                    List.of(new ScolariteService.Tranche(null, 50_000, auj.plusMonths(1))));
        }
        scolarite.encaisser(jean.getId(), 10_000, ModePaiement.ESPECES, null, null, "Marie Dupont", "admin@gmail.com");
        var paiement = de(parentId).stream().filter(n -> n.getType() == TypeNotification.PAIEMENT).findFirst().orElseThrow();
        long avant = notifications.nonLues(parentId);
        assertThat(notifications.ouvrir(paiement.getId(), parentId)).isEqualTo("/parent/scolarite");
        assertThat(notifications.nonLues(parentId)).isEqualTo(avant - 1);
        assertThat(notifications.ouvrir(paiement.getId(), adminId)).as("notification d'un autre").isNull();
        notifications.toutLire(parentId);
        assertThat(notifications.nonLues(parentId)).isZero();
    }

    /** Données de démonstration sans emploi du temps : un cours de mathématiques du professeur dans la classe. */
    static void coursDemo(mon_etab.ci.projet_mon_etab_v11.repository.CoursRepository cours, mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository matieres,
                          mon_etab.ci.projet_mon_etab_v11.entity.Enseignant prof, mon_etab.ci.projet_mon_etab_v11.entity.Classe classe) {
        if (cours.findByEnseignantAndClasseOrderByJourAscHeureDebutAsc(prof, classe).isEmpty()) {
            var m = matieres.findAll().stream().findFirst().orElseGet(() -> {
                var n = new mon_etab.ci.projet_mon_etab_v11.entity.Matiere();
                n.setNom("Mathématiques");
                return matieres.save(n);
            });
            cours.save(mon_etab.ci.projet_mon_etab_v11.entity.Cours.builder().enseignant(prof).classe(classe).matiere(m)
                    .jour(java.time.DayOfWeek.MONDAY).heureDebut(java.time.LocalTime.of(8, 0)).dureeEnMinutes(60).salle("A1").build());
        }
    }
}
