package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.MessageDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MessageController {

    private final MessageService messageService;

    @PostMapping
    public ResponseEntity<MessageDTO> envoyerMessage(@RequestBody MessageDTO messageDTO) {
        MessageDTO message = messageService.sendMessage(messageDTO);
        return ResponseEntity.ok(message);
    }

    @GetMapping("/expediteur/{expediteurId}")
    public ResponseEntity<List<MessageDTO>> getMessagesByExpediteur(@PathVariable Long expediteurId) {
        List<MessageDTO> messages = messageService.getMessagesSent(expediteurId);
        return ResponseEntity.ok(messages);
    }

    @GetMapping("/destinataire/{destinataireId}")
    public ResponseEntity<List<MessageDTO>> getMessagesByDestinataire(@PathVariable Long destinataireId) {
        List<MessageDTO> messages = messageService.getMessagesReceived(destinataireId);
        return ResponseEntity.ok(messages);
    }

    @GetMapping("/conversation")
    public ResponseEntity<List<MessageDTO>> getConversation(
            @RequestParam Long utilisateur1Id,
            @RequestParam Long utilisateur2Id) {
        List<MessageDTO> messages = messageService.getConversation(utilisateur1Id, utilisateur2Id);
        return ResponseEntity.ok(messages);
    }
}