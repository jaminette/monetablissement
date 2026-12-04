package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MatiereClasseDTO {
    private Long id;
    private MatiereDTO matiere;
    private ClasseDTO classe;
    private Double coefficient;
    private Integer heuresParSemaine;
    private String importance;
}