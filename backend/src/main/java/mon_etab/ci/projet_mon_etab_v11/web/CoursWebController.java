package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.web.bind.annotation.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

/** Espace Direction (Angular) : cours de la semaine type, conflits d'horaire, emplois du temps. */
@RestController
@RequestMapping("/web-api/direction/cours")
@RequiredArgsConstructor
public class CoursWebController {

    private final CoursService coursService;
    private final ClasseService classeService;
    private final MatiereService matiereService;
    private final EnseignantService enseignantService;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}

    public record Cours(Long id, Long matiereId, String matiere, Long classeId, String classe, Long enseignantId, String enseignant,
                        String jour, String heureDebut, int dureeEnMinutes, String salle) {}

    public record Choix(List<Ref> classes, List<Ref> matieres, List<Ref> enseignants) {}

    public record Saisie(Long matiereId, Long classeId, Long enseignantId, String jour, String heureDebut, Integer dureeEnMinutes, String salle, Long coursId) {}

    public record Conflits(List<Cours> enseignant, List<Cours> classe, List<Cours> salle) {}

    static Cours cours(CoursDTO c) {
        var e = c.getEnseignant();
        return new Cours(c.getId(), c.getMatiere() == null ? null : c.getMatiere().getId(), c.getMatiere() == null ? null : c.getMatiere().getNom(),
                c.getClasse() == null ? null : c.getClasse().getId(), c.getClasse() == null ? null : c.getClasse().getNom(),
                e == null ? null : e.getId(), e == null ? null : (Objects.toString(e.getPrenom(), "") + " " + Objects.toString(e.getNom(), "")).trim(),
                c.getJour() == null ? null : c.getJour().name(), c.getHeureDebut() == null ? null : c.getHeureDebut().toString(), c.getDureeEnMinutes(), c.getSalle());
    }

    private static final Comparator<Cours> ORDRE = Comparator.comparing((Cours c) -> c.jour() == null ? 9 : DayOfWeek.valueOf(c.jour()).getValue())
            .thenComparing(c -> Objects.toString(c.heureDebut(), ""));

    @GetMapping
    public List<Cours> liste(@RequestParam(required = false) Long classeId) {
        var l = classeId == null ? coursService.getAllCours() : coursService.getCoursByClasse(classeId);
        return l.stream().map(CoursWebController::cours).sorted(ORDRE).toList();
    }

    @GetMapping("/choix")
    public Choix choix() {
        Comparator<Ref> parNom = Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER);
        return new Choix(classeService.getAllClasses().stream().map(c -> new Ref(c.getId(), c.getNom())).sorted(parNom).toList(),
                matiereService.getAllMatieres().stream().map(m -> new Ref(m.getId(), m.getNom())).sorted(parNom).toList(),
                enseignantService.getAllEnseignants().stream().map(e -> new Ref(e.getId(), e.getPrenom() + " " + e.getNom())).sorted(parNom).toList());
    }

    /** Enseignants affectés à la matière dans la classe (vide : aucun). */
    @GetMapping("/enseignants")
    public List<Ref> enseignants(@RequestParam Long matiereId, @RequestParam Long classeId) {
        return enseignantService.getEnseignantsByMatiereAndClasse(matiereId, classeId).stream()
                .map(e -> new Ref(e.getId(), e.getPrenom() + " " + e.getNom())).toList();
    }

    @GetMapping("/{id}")
    public Cours un(@PathVariable Long id) {
        return cours(coursService.getCoursById(id));
    }

    @PostMapping("/conflits")
    public Conflits conflits(@RequestBody Saisie s) {
        if (s.enseignantId() == null || s.classeId() == null || s.jour() == null || s.heureDebut() == null || s.dureeEnMinutes() == null) {
            return new Conflits(List.of(), List.of(), List.of());
        }
        DayOfWeek jour = DayOfWeek.valueOf(s.jour());
        LocalTime h = LocalTime.parse(s.heureDebut());
        var salle = s.salle() == null || s.salle().isBlank() ? List.<CoursDTO>of()
                : coursService.detecterConflitsSalle(s.salle().trim(), jour, h, s.dureeEnMinutes(), s.coursId());
        return new Conflits(
                coursService.detecterConflitsEnseignant(s.enseignantId(), jour, h, s.dureeEnMinutes(), s.coursId()).stream().map(CoursWebController::cours).toList(),
                coursService.detecterConflitsClasse(s.classeId(), jour, h, s.dureeEnMinutes(), s.coursId()).stream().map(CoursWebController::cours).toList(),
                salle.stream().map(CoursWebController::cours).toList());
    }

    @PostMapping
    public Cours creer(@RequestBody Saisie s) {
        var c = coursService.addCours(dto(s));
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Cours planifié : " + resume(c));
        return cours(c);
    }

    @PutMapping("/{id}")
    public Cours modifier(@PathVariable Long id, @RequestBody Saisie s) {
        var c = coursService.updateCours(id, dto(s));
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Cours modifié : " + resume(c));
        return cours(c);
    }

    @DeleteMapping("/{id}")
    public void supprimer(@PathVariable Long id) {
        var c = coursService.getCoursById(id);
        coursService.deleteCours(id);
        journal.noter(DomaineJournal.SCOLARITE, "Suppression", "Cours supprimé : " + resume(c));
    }

    private static CoursDTO dto(Saisie s) {
        if (s.matiereId() == null || s.classeId() == null || s.enseignantId() == null) {
            throw new IllegalArgumentException("Choisissez la matière, la classe et l'enseignant.");
        }
        if (s.jour() == null || s.heureDebut() == null || s.heureDebut().isBlank()) throw new IllegalArgumentException("Choisissez le jour et l'heure de début.");
        int duree = s.dureeEnMinutes() == null ? 60 : s.dureeEnMinutes();
        if (duree < 15 || duree > 240) throw new IllegalArgumentException("La durée doit être comprise entre 15 minutes et 4 heures.");
        LocalTime h = LocalTime.parse(s.heureDebut());
        if (h.isBefore(LocalTime.of(6, 0)) || h.plusMinutes(duree).isAfter(LocalTime.of(21, 0)) || h.plusMinutes(duree).isBefore(h)) {
            throw new IllegalArgumentException("Le cours doit se tenir entre 6 h et 21 h.");
        }
        return CoursDTO.builder()
                .matiere(MatiereDTO.builder().id(s.matiereId()).build())
                .enseignant(EnseignantDTO.builder().id(s.enseignantId()).build())
                .classe(ClasseDTO.builder().id(s.classeId()).build())
                .salle(s.salle() == null || s.salle().isBlank() ? null : s.salle().trim())
                .jour(DayOfWeek.valueOf(s.jour()))
                .heureDebut(h)
                .dureeEnMinutes(duree)
                .build();
    }

    private static String resume(CoursDTO c) {
        var x = cours(c);
        return Objects.toString(x.matiere(), "cours") + (x.classe() != null ? " en " + x.classe() : "") + ", " + x.jour() + " " + x.heureDebut();
    }
}
