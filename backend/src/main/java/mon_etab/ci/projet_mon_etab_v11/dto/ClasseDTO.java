package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClasseDTO {
    private Long id;
    private String nom;
    private Long filiereId;
    private String filiereNom;
    private String filiereCode;
    private String niveau;
    private List<EleveDTO> eleves;
}
