package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/enseignants")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class EnseignantController {

    private final EnseignantService enseignantService;
    private final ClasseService classeService;
    private final EleveService eleveService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final CoursService coursService;

    // ===== LISTE DES ENSEIGNANTS =====
    @GetMapping
    public ResponseEntity<List<EnseignantDTO>> getAllEnseignants() {
        List<EnseignantDTO> enseignants = enseignantService.getAllEnseignants();
        return ResponseEntity.ok(enseignants);
    }

    // ===== PROFIL ENSEIGNANT =====
    @GetMapping("/{enseignantId}")
    public ResponseEntity<EnseignantDTO> getProfilEnseignant(@PathVariable Long enseignantId) {
        EnseignantDTO enseignant = enseignantService.getEnseignantById(enseignantId);
        return ResponseEntity.ok(enseignant);
    }

    // ===== GESTION DES CLASSES =====
    @GetMapping("/{enseignantId}/classes")
    public ResponseEntity<List<ClasseDTO>> getMesClasses(@PathVariable Long enseignantId) {
        List<ClasseDTO> classes = classeService.getAllClasses();
        return ResponseEntity.ok(classes);
    }

    @GetMapping("/{enseignantId}/classes/{classeId}/eleves")
    public ResponseEntity<List<EleveDTO>> getElevesDeClasse(
            @PathVariable Long enseignantId,
            @PathVariable Long classeId) {
        List<EleveDTO> eleves = eleveService.getElevesByClasse(classeId);
        return ResponseEntity.ok(eleves);
    }

    @GetMapping("/{enseignantId}/eleves")
    public ResponseEntity<List<EleveDTO>> getTousLesEleves(@PathVariable Long enseignantId) {
        // Pour simplifier, on retourne tous les élèves - à adapter selon les besoins
        List<EleveDTO> eleves = eleveService.getAllEleves();
        return ResponseEntity.ok(eleves);
    }

    // ===== GESTION DES NOTES =====
    @PostMapping("/{enseignantId}/notes")
    public ResponseEntity<NoteDTO> saisirNote(
            @PathVariable Long enseignantId,
            @RequestBody NoteDTO noteDTO) {
        NoteDTO noteSauvegardee = noteService.saveNote(noteDTO);
        return ResponseEntity.ok(noteSauvegardee);
    }

    @PutMapping("/{enseignantId}/notes/{noteId}")
    public ResponseEntity<NoteDTO> modifierNote(
            @PathVariable Long enseignantId,
            @PathVariable Long noteId,
            @RequestBody NoteDTO noteDTO) {
        NoteDTO noteModifiee = noteService.saveNote(noteDTO);
        return ResponseEntity.ok(noteModifiee);
    }

    @GetMapping("/{enseignantId}/notes/eleve/{eleveId}")
    public ResponseEntity<List<NoteDTO>> getNotesEleve(
            @PathVariable Long enseignantId,
            @PathVariable Long eleveId) {
        List<NoteDTO> notes = noteService.getNotesByEleve(eleveId);
        return ResponseEntity.ok(notes);
    }

    // ===== GESTION DES ABSENCES =====
    @PostMapping("/{enseignantId}/absences")
    public ResponseEntity<AbsenceDTO> marquerAbsence(
            @PathVariable Long enseignantId,
            @RequestBody AbsenceDTO absenceDTO) {
        AbsenceDTO absenceSauvegardee = absenceService.addAbsence(absenceDTO);
        return ResponseEntity.ok(absenceSauvegardee);
    }

    @GetMapping("/{enseignantId}/absences/eleve/{eleveId}")
    public ResponseEntity<List<AbsenceDTO>> getAbsencesEleve(
            @PathVariable Long enseignantId,
            @PathVariable Long eleveId) {
        List<AbsenceDTO> absences = absenceService.getAbsencesByEleve(eleveId);
        return ResponseEntity.ok(absences);
    }

    // ===== EMPLOI DU TEMPS =====
    @GetMapping("/{enseignantId}/emploi-du-temps")
    public ResponseEntity<List<CoursDTO>> getEmploiDuTemps(@PathVariable Long enseignantId) {
        List<CoursDTO> cours = coursService.getCoursByEnseignant(enseignantId);
        return ResponseEntity.ok(cours);
    }

    @GetMapping("/{enseignantId}/cours-aujourd-hui")
    public ResponseEntity<List<CoursDTO>> getCoursAujourdhui(@PathVariable Long enseignantId) {
        List<CoursDTO> cours = coursService.getCoursByEnseignant(enseignantId);
        return ResponseEntity.ok(cours);
    }
}