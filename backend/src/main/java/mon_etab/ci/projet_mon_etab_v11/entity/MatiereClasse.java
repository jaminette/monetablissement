package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "matiere_classe", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"matiere_id", "classe_id"})
})
public class MatiereClasse extends RattacheEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @Column(nullable = false)
    private Double coefficient;

    // Nombre d'heures par semaine pour cette matière dans cette classe
    private Integer heuresParSemaine;

    // Optionnel : importance de la matière dans cette classe
    private String importance; // PRINCIPALE, SECONDAIRE, OPTIONNELLE

    /** Unité d'enseignement (système LMD) ; null hors LMD. */
    @ManyToOne
    @JoinColumn(name = "ue_id")
    private UniteEnseignement ue;
}