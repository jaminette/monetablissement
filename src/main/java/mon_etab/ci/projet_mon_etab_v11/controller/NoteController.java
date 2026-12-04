package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.NoteDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class NoteController {

    private final NoteService noteService;

    @PostMapping
    public ResponseEntity<NoteDTO> creerNote(@RequestBody NoteDTO noteDTO) {
        NoteDTO note = noteService.saveNote(noteDTO);
        return ResponseEntity.ok(note);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> supprimerNote(@PathVariable Long id) {
        noteService.deleteNote(id);
        return ResponseEntity.ok("Note supprimée avec succès");
    }

    @GetMapping("/eleve/{eleveId}")
    public ResponseEntity<List<NoteDTO>> getNotesByEleve(@PathVariable Long eleveId) {
        List<NoteDTO> notes = noteService.getNotesByEleve(eleveId);
        return ResponseEntity.ok(notes);
    }

    @GetMapping("/eleve/{eleveId}/matiere/{matiereId}")
    public ResponseEntity<List<NoteDTO>> getNotesByEleveEtMatiere(
            @PathVariable Long eleveId,
            @PathVariable Long matiereId) {
        List<NoteDTO> notes = noteService.getNotesByEleveAndMatiere(eleveId, matiereId);
        return ResponseEntity.ok(notes);
    }
}