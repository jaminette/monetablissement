package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/parents")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ParentController {

    private final ParentService parentService;
    private final EleveService eleveService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final MessageService messageService;
    private final RendezVousService rendezVousService;

    // ===== PROFIL PARENT =====
    @GetMapping("/{parentId}")
    public ResponseEntity<ParentDTO> getProfilParent(@PathVariable Long parentId) {
        ParentDTO parent = parentService.getParentById(parentId);
        return ResponseEntity.ok(parent);
    }

    // ===== GESTION DES ENFANTS =====
    @GetMapping("/{parentId}/enfants")
    public ResponseEntity<List<EleveDTO>> getMesEnfants(@PathVariable Long parentId) {
        // Pour simplifier, on retourne tous les élèves - à adapter selon la logique métier
        List<EleveDTO> enfants = eleveService.getAllEleves();
        return ResponseEntity.ok(enfants);
    }

    // ===== SUIVI SCOLAIRE DES ENFANTS =====
    @GetMapping("/{parentId}/enfants/{eleveId}/notes")
    public ResponseEntity<List<NoteDTO>> getNotesEnfant(
            @PathVariable Long parentId,
            @PathVariable Long eleveId) {
        List<NoteDTO> notes = noteService.getNotesByEleve(eleveId);
        return ResponseEntity.ok(notes);
    }

    // ===== ABSENCES DES ENFANTS =====
    @GetMapping("/{parentId}/enfants/{eleveId}/absences")
    public ResponseEntity<List<AbsenceDTO>> getAbsencesEnfant(
            @PathVariable Long parentId,
            @PathVariable Long eleveId) {
        List<AbsenceDTO> absences = absenceService.getAbsencesByEleve(eleveId);
        return ResponseEntity.ok(absences);
    }

    // ===== MESSAGERIE =====
    @GetMapping("/{parentId}/messages")
    public ResponseEntity<List<MessageDTO>> getMessages(@PathVariable Long parentId) {
        List<MessageDTO> messages = messageService.getMessagesReceived(parentId);
        return ResponseEntity.ok(messages);
    }

    @PostMapping("/{parentId}/messages")
    public ResponseEntity<MessageDTO> envoyerMessage(
            @PathVariable Long parentId,
            @RequestBody MessageDTO messageDTO) {
        MessageDTO messageEnvoye = messageService.sendMessage(messageDTO);
        return ResponseEntity.ok(messageEnvoye);
    }

    // ===== RENDEZ-VOUS =====
    @GetMapping("/{parentId}/rendez-vous")
    public ResponseEntity<List<RendezVousDTO>> getRendezVous(@PathVariable Long parentId) {
        List<RendezVousDTO> rendezVous = rendezVousService.getRendezVousByParent(parentId);
        return ResponseEntity.ok(rendezVous);
    }

    @PostMapping("/{parentId}/rendez-vous")
    public ResponseEntity<RendezVousDTO> prendreRendezVous(
            @PathVariable Long parentId,
            @RequestBody RendezVousDTO rendezVousDTO) {
        RendezVousDTO rendezVous = rendezVousService.addRendezVous(rendezVousDTO);
        return ResponseEntity.ok(rendezVous);
    }
}