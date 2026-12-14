package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.controller.AccueilController;
import mon_etab.ci.projet_mon_etab_v11.dto.AbsenceDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EvaluationDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.NoteDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Incident;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import mon_etab.ci.projet_mon_etab_v11.enums.Sanction;
import mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import mon_etab.ci.projet_mon_etab_v11.service.VieScolaireService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AbsenceService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.CoursService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EvaluationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Vues d'un élève partagées par l'espace Élève et l'espace Parent : bulletin, absences, emploi du temps, vie scolaire, suivi. */
@Component
@RequiredArgsConstructor
public class FamilleVue {

    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final CoursService coursService;
    private final EvaluationService evaluationService;
    private final VieScolaireService vie;
    private final CalendrierScolaire calendrier;

    public record EleveCourt(Long id, String prenom, String nom, Long classeId, String classe, String photo, String matricule, String email) {}
    public record NoteV(Long id, String matiere, String type, Double valeur, String appreciation) {}
    public record PeriodeV(int ordre, String libelle, boolean verrouillee, boolean courante, Double moyenne, List<NoteV> notes) {}
    public record Bulletin(EleveCourt eleve, String nomPeriode, List<PeriodeV> periodes) {}
    public record AbsenceV(Long id, LocalDate date, String type, String typeLibelle, String cours, String motif, String statut, String statutLibelle) {}
    public record Absences(EleveCourt eleve, long absences, long retards, long justifiees, long nonJustifiees, long enAttente, List<AbsenceV> liste) {}
    public record Edt(EleveCourt eleve, List<CoursWebController.Cours> cours) {}
    public record Devoir(LocalDate pourLe, String matiere, String travail) {}
    public record SeanceV(LocalDate date, String matiere, String contenu) {}
    public record Remarque(LocalDate date, String sanction, String nature, String detail) {}
    public record VieScolaire(EleveCourt eleve, List<Devoir> aFaire, List<SeanceV> recentes, List<Remarque> remarques) {}
    public record EvalAVenir(Long id, LocalDate date, String matiere, String intitule, String detail) {}
    /** Suivi du jour et du trimestre : tableau de bord de l'élève et du parent. */
    public record Suivi(EleveCourt eleve, String trimestre, Double moyenne, List<NoteV> dernieresNotes, long absTrimestre, long retardsTrimestre,
                        long absencesTotal, long aJustifier, boolean absentAujourdhui, boolean retardAujourdhui, List<AbsenceV> dernieresAbsences,
                        List<EvalAVenir> evaluationsAVenir, LocalTime maintenant, AccueilController.Hero hero, List<CoursWebController.Cours> coursDuJour) {}

    public static EleveCourt court(Eleve e) {
        return new EleveCourt(e.getId(), e.getPrenom(), e.getNom(), e.getClasse() != null ? e.getClasse().getId() : null,
                e.getClasse() != null ? e.getClasse().getNom() : null, PhotoService.url(e.getPhotoPath()), e.getMatricule(), e.getEmail());
    }

    public Bulletin bulletin(Eleve e) {
        int courante = calendrier.getPeriodeCourante().ordre();
        List<PeriodeV> periodes = calendrier.getPeriodes().stream().map(p -> {
            List<NoteV> notes = noteService.getNotesByEleveAndTrimestre(e.getId(), p.trimestre()).stream().map(FamilleVue::note).toList();
            Double moy = notes.stream().map(NoteV::valeur).filter(Objects::nonNull).mapToDouble(Double::doubleValue).average().stream().boxed().findFirst().orElse(null);
            return new PeriodeV(p.ordre(), p.libelle(), p.verrouillee(), p.ordre() == courante, moy, notes);
        }).toList();
        return new Bulletin(court(e), calendrier.getNomPeriode(), periodes);
    }

    public Absences absences(Eleve e) {
        var l = trier(absenceService.getAbsencesByEleve(e.getId()));
        return new Absences(court(e), l.stream().filter(a -> a.getType() == AbsenceType.ABSENCE).count(),
                l.stream().filter(a -> a.getType() == AbsenceType.LATE).count(),
                l.stream().filter(a -> a.getStatut() == AbsenceStatus.JUSTIFIED).count(),
                l.stream().filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED).count(),
                l.stream().filter(a -> a.getStatut() == AbsenceStatus.PENDING).count(),
                l.stream().map(FamilleVue::absence).toList());
    }

    public Edt edt(Eleve e) {
        List<CoursWebController.Cours> cours = e.getClasse() == null ? List.of()
                : coursService.getCoursByClasse(e.getClasse().getId()).stream().map(CoursWebController::cours).toList();
        return new Edt(court(e), cours);
    }

    public VieScolaire vieScolaire(Eleve e) {
        if (e.getClasse() == null) {
            return new VieScolaire(court(e), List.of(), List.of(), List.of());
        }
        LocalDate auj = LocalDate.now();
        return new VieScolaire(court(e),
                vie.aFaire(e.getClasse().getId()).stream().map(s -> new Devoir(s.getPourLe(), s.getMatiere().getNom(), s.getTravail())).toList(),
                vie.cahierClasse(e.getClasse().getId(), auj.minusDays(14), auj).stream().filter(s -> s.getContenu() != null)
                        .map(s -> new SeanceV(s.getDate(), s.getMatiere().getNom(), s.getContenu())).toList(),
                vie.incidentsEleve(e.getId()).stream().filter(Incident::isTraite).filter(i -> i.getSanction() != Sanction.SANS_SUITE)
                        .map(i -> new Remarque(i.getDate(), i.getSanction().getLibelle(), i.getNature().getLibelle(), i.getDetailSanction())).toList());
    }

    public Suivi suivi(Eleve e, int nbNotes, int nbEvals) {
        LocalDate auj = LocalDate.now();
        var courant = calendrier.trimestreCourant();
        LocalDate[] bornes = calendrier.bornes(courant);
        Double moyenne = null;
        try {
            moyenne = noteService.calculerMoyenneTrimestrielle(e.getId(), courant);
        } catch (RuntimeException ignore) {
            // pas encore de note
        }
        var notes = noteService.getNotesByEleve(e.getId()).stream()
                .sorted(Comparator.comparing(NoteDTO::getId, Comparator.nullsFirst(Comparator.naturalOrder())).reversed())
                .limit(nbNotes).map(FamilleVue::note).toList();
        var abs = trier(absenceService.getAbsencesByEleve(e.getId()));
        var duTrimestre = abs.stream().filter(a -> a.getDate() != null && !a.getDate().isBefore(bornes[0]) && !a.getDate().isAfter(bornes[1])).toList();
        var duJour = abs.stream().filter(a -> auj.equals(a.getDate())).toList();
        List<EvaluationDTO> aVenir = List.of();
        List<CoursDTO> coursDuJour = List.of();
        if (e.getClasse() != null) {
            try {
                aVenir = evaluationService.getEvaluationsAVenirPourClasse(e.getClasse().getId());
            } catch (RuntimeException ignore) {
                // facultatif, comme sur l'ancienne page
            }
            coursDuJour = coursService.getCoursByClasse(e.getClasse().getId()).stream()
                    .filter(c -> c.getJour() == auj.getDayOfWeek() && c.getHeureDebut() != null)
                    .sorted(Comparator.comparing(CoursDTO::getHeureDebut)).toList();
        }
        return new Suivi(court(e), calendrier.libelle(courant), moyenne != null && moyenne > 0 ? moyenne : null, notes,
                duTrimestre.stream().filter(a -> a.getType() == AbsenceType.ABSENCE).count(),
                duTrimestre.stream().filter(a -> a.getType() == AbsenceType.LATE).count(), abs.size(),
                abs.stream().filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED).count(),
                duJour.stream().anyMatch(a -> a.getType() == AbsenceType.ABSENCE), duJour.stream().anyMatch(a -> a.getType() == AbsenceType.LATE),
                abs.stream().limit(4).map(FamilleVue::absence).toList(),
                aVenir.stream().limit(nbEvals).map(ev -> new EvalAVenir(ev.getId(), ev.getDateEvaluation(), ev.getMatiere() != null ? ev.getMatiere().getNom() : null,
                        ev.getTypeNote(), ev.getDescription() != null && !ev.getDescription().isBlank() ? ev.getDescription()
                        : (ev.getDureeMinutes() != null ? ev.getDureeMinutes() + " min" : null))).toList(),
                LocalTime.now().withNano(0), AccueilController.hero(coursDuJour, false), coursDuJour.stream().map(CoursWebController::cours).toList());
    }

    private static List<AbsenceDTO> trier(List<AbsenceDTO> l) {
        return (l == null ? List.<AbsenceDTO>of() : l).stream()
                .sorted(Comparator.comparing(AbsenceDTO::getDate, Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }

    private static NoteV note(NoteDTO n) {
        return new NoteV(n.getId(), n.getMatiere() != null ? n.getMatiere().getNom() : null, n.getType() != null ? n.getType().getDisplayName() : "Évaluation",
                n.getValeur(), n.getAppreciation() == null || n.getAppreciation().isBlank() ? null : n.getAppreciation());
    }

    private static AbsenceV absence(AbsenceDTO a) {
        return new AbsenceV(a.getId(), a.getDate(), a.getType() != null ? a.getType().name() : null, a.getType() != null ? a.getType().getDisplayName() : null,
                a.getCours() != null && a.getCours().getMatiere() != null ? a.getCours().getMatiere().getNom() : null,
                a.getMotif() == null || a.getMotif().isBlank() ? null : a.getMotif(),
                a.getStatut() != null ? a.getStatut().name() : null, a.getStatut() != null ? a.getStatut().getDisplayName() : null);
    }
}
