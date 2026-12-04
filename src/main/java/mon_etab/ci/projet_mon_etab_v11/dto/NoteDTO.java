package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.GradeType;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NoteDTO {
    private Long id;
    private EleveDTO eleve;
    private MatiereDTO matiere;
    private Double valeur;
    private String appreciation;
    private GradeType type;
    private Trimestre trimestre;
}
