package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.repository.EvaluationRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/eleves")
@RequiredArgsConstructor
public class EleveController {

    private final EleveService eleveService;
    private final CoursService coursService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final EvaluationRepository evaluationRepository;

    // ===== LISTE DES ÉLÈVES =====
    @GetMapping
    public ResponseEntity<List<EleveDTO>> getAllEleves() {
        List<EleveDTO> eleves = eleveService.getAllEleves();
        return ResponseEntity.ok(eleves);
    }

    // ===== PROFIL ÉLÈVE =====
    @GetMapping("/{eleveId}")
    public ResponseEntity<EleveDTO> getProfilEleve(@PathVariable Long eleveId) {
        EleveDTO eleve = eleveService.getEleveById(eleveId);
        return ResponseEntity.ok(eleve);
    }

    // ===== EMPLOI DU TEMPS =====
    @GetMapping("/{eleveId}/emploi-du-temps")
    public ResponseEntity<List<CoursDTO>> getEmploiDuTemps(@PathVariable Long eleveId) {
        // Pour simplifier, on récupère d'abord l'élève pour avoir sa classe
        EleveDTO eleve = eleveService.getEleveById(eleveId);
        if (eleve.getClasse() != null) {
            List<CoursDTO> cours = coursService.getCoursByClasse(eleve.getClasse().getId());
            return ResponseEntity.ok(cours);
        }
        return ResponseEntity.ok(java.util.Collections.emptyList());
    }

    // ===== NOTES ET BULLETINS =====
    @GetMapping("/{eleveId}/notes")
    public ResponseEntity<List<NoteDTO>> getNotes(@PathVariable Long eleveId) {
        List<NoteDTO> notes = noteService.getNotesByEleve(eleveId);
        return ResponseEntity.ok(notes);
    }

    @GetMapping("/{eleveId}/notes/matiere/{matiereId}")
    public ResponseEntity<List<NoteDTO>> getNotesByMatiere(
            @PathVariable Long eleveId, 
            @PathVariable Long matiereId) {
        List<NoteDTO> notes = noteService.getNotesByEleveAndMatiere(eleveId, matiereId);
        return ResponseEntity.ok(notes);
    }

    @GetMapping("/{eleveId}/notes/trimestre/{trimestre}")
    public ResponseEntity<List<NotesParMatiereDTO>> getNotesParMatiereParTrimestre(
            @PathVariable Long eleveId,
            @PathVariable String trimestre) {
        
        // Convertir le string en enum Trimestre
        mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestreEnum;
        try {
            trimestreEnum = mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.valueOf(trimestre.toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        
        List<NotesParMatiereDTO> notesParMatiere = noteService.getNotesGroupeesParMatiere(eleveId, trimestreEnum);
        return ResponseEntity.ok(notesParMatiere);
    }

    // ===== ABSENCES =====
    @GetMapping("/{eleveId}/absences")
    public ResponseEntity<List<AbsenceDTO>> getAbsences(@PathVariable Long eleveId) {
        List<AbsenceDTO> absences = absenceService.getAbsencesByEleve(eleveId);
        return ResponseEntity.ok(absences);
    }
}