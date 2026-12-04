package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import java.time.LocalDateTime;
import mon_etab.ci.projet_mon_etab_v11.enums.RendezVousStatut;
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RendezVousDTO {
    private Long id;
    private ParentLightDTO parent;
    private EnseignantLightDTO enseignant;
    private LocalDateTime dateHeure;
    private String motif;
    private RendezVousStatut statut;
}