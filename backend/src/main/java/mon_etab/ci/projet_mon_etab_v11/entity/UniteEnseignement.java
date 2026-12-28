package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

/** Unité d'enseignement (LMD) d'une classe : regroupe des matières (ECUE) et vaut un nombre de crédits. */
@Entity
@Table(name = "unites_enseignement", uniqueConstraints = @UniqueConstraint(columnNames = {"classe_id", "code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UniteEnseignement extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "classe_id")
    private Classe classe;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 120)
    private String intitule;

    private int credits;

    /** Ordre du semestre (1, 2) ; null : toute l'année. */
    private Integer periode;
}
