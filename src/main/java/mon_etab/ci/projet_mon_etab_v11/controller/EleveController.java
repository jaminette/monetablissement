package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EvaluationRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.NoteEvaluationRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/eleves")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class EleveController {

    private final EleveService eleveService;
    private final CoursService coursService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final NoteEvaluationRepository noteEvaluationRepository;
    private final EvaluationRepository evaluationRepository;
    private final EleveRepository eleveRepository;




    // ===== DEBUG ENDPOINT =====
    @GetMapping("/{eleveId}/debug-notes")
    public ResponseEntity<Map<String, Object>> debugNotes(@PathVariable Long eleveId) {
        Map<String, Object> debug = new HashMap<>();
        try {
            // Notes classiques
            List<NoteDTO> notesClassiques = noteService.getNotesByEleve(eleveId);
            debug.put("notes_classiques_count", notesClassiques.size());
            debug.put("notes_classiques", notesClassiques);

            // Notes par trimestre
            debug.put("notes_t1", noteService.getNotesByEleveAndTrimestre(eleveId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.TRIMESTRE1));
            debug.put("notes_t2", noteService.getNotesByEleveAndTrimestre(eleveId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.TRIMESTRE2));
            debug.put("notes_t3", noteService.getNotesByEleveAndTrimestre(eleveId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.TRIMESTRE3));

            // Informations élève
            EleveDTO eleve = eleveService.getEleveById(eleveId);
            debug.put("eleve_id", eleve.getId());
            debug.put("eleve_nom", eleve.getNom() + " " + eleve.getPrenom());
            debug.put("eleve_classe", eleve.getClasse() != null ? eleve.getClasse().getNom() : "Aucune");

            // Vérifier les NoteEvaluation
            var eleveEntity = eleveRepository.findById(eleveId).orElse(null);
            if (eleveEntity != null) {
                var notesEvaluation = noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleveEntity);
                debug.put("notes_evaluation_count", notesEvaluation.size());
                debug.put("notes_evaluation", notesEvaluation.stream().map(ne -> {
                    var map = new HashMap<String, Object>();
                    map.put("id", ne.getId());
                    map.put("note", ne.getNoteObtenue());
                    map.put("statut", ne.getStatut());
                    map.put("evaluation_type", ne.getEvaluation().getTypeNote());
                    map.put("evaluation_date", ne.getEvaluation().getDateEvaluation());
                    map.put("evaluation_statut", ne.getEvaluation().getStatut());
                    map.put("matiere", ne.getEvaluation().getMatiere().getNom());
                    return map;
                }).toList());
            }

        } catch (Exception e) {
            debug.put("error", e.getMessage());
            e.printStackTrace();
        }
        return ResponseEntity.ok(debug);
    }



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