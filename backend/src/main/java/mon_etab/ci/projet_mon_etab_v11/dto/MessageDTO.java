package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageDTO {
    private Long id;
    private UtilisateurDTO expediteur;   // nom, prénom, role
    private UtilisateurDTO destinataire; // nom, prénom, role
    private String contenu;
    private LocalDateTime dateEnvoi;
}
