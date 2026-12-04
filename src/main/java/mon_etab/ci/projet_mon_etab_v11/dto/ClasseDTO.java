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
    private List<EleveDTO> eleves;
}
