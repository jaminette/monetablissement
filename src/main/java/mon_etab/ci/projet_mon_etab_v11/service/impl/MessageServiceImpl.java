package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.MessageDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.UtilisateurDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Message;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.repository.MessageRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MessageService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    public MessageDTO sendMessage(MessageDTO dto) {
        Utilisateur expediteur = utilisateurRepository.findById(dto.getExpediteur().getId())
                .orElseThrow(() -> new RuntimeException("Expéditeur non trouvé"));

        Utilisateur destinataire = utilisateurRepository.findById(dto.getDestinataire().getId())
                .orElseThrow(() -> new RuntimeException("Destinataire non trouvé"));

        Message message = Message.builder()
                .expediteur(expediteur)
                .destinataire(destinataire)
                .contenu(dto.getContenu())
                .dateEnvoi(LocalDateTime.now())
                .build();

        return mapToDTO(messageRepository.save(message));
    }


    @Override
    public List<MessageDTO> getMessagesSent(Long userId) {
        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));

        return messageRepository.findByExpediteurOrderByDateEnvoiDesc(user)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<MessageDTO> getMessagesReceived(Long userId) {
        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));

        return messageRepository.findByDestinataireOrderByDateEnvoiDesc(user)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<MessageDTO> getConversation(Long userId1, Long userId2) {
        Utilisateur user1 = utilisateurRepository.findById(userId1)
                .orElseThrow(() -> new RuntimeException("Utilisateur 1 non trouvé"));
        Utilisateur user2 = utilisateurRepository.findById(userId2)
                .orElseThrow(() -> new RuntimeException("Utilisateur 2 non trouvé"));

        return messageRepository
                .findByExpediteurAndDestinataireOrDestinataireAndExpediteurOrderByDateEnvoiAsc(
                        user1, user2, user1, user2
                )
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    private MessageDTO mapToDTO(Message message) {
        return MessageDTO.builder()
                .id(message.getId())
                .expediteur(UtilisateurDTO.builder()
                        .id(message.getExpediteur().getId())
                        .nom(message.getExpediteur().getNom())
                        .prenom(message.getExpediteur().getPrenom())
                        .role(message.getExpediteur().getRole())
                        .build())
                .destinataire(UtilisateurDTO.builder()
                        .id(message.getDestinataire().getId())
                        .nom(message.getDestinataire().getNom())
                        .prenom(message.getDestinataire().getPrenom())
                        .role(message.getDestinataire().getRole())
                        .build())
                .contenu(message.getContenu())
                .dateEnvoi(message.getDateEnvoi())
                .build();
    }


}
