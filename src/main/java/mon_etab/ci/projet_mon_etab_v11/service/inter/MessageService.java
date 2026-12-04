package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.MessageDTO;

import java.util.List;

public interface MessageService {

    MessageDTO sendMessage(MessageDTO dto);

    List<MessageDTO> getMessagesSent(Long userId);

    List<MessageDTO> getMessagesReceived(Long userId);

    List<MessageDTO> getConversation(Long userId1, Long userId2);
}
