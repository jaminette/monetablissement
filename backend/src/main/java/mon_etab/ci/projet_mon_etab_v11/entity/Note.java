package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.GradeType;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Note extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private Eleve eleve;

    @ManyToOne
    private Matiere matiere;

    private Double valeur;

    private String appreciation;

    @Enumerated(EnumType.STRING)
    private GradeType type;

    @Enumerated(EnumType.STRING)
    private Trimestre trimestre;


    // Lien vers l'évaluation d'origine pour éviter les doublons
    private Long evaluationId;

}
