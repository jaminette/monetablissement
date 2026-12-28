package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DecisionFinAnnee;

/** Parcours d'un élève : sa classe et la décision de fin d'année, pour chaque année scolaire. */
@Entity
@Table(name = "scolarites", uniqueConstraints = @UniqueConstraint(columnNames = {"eleve_id", "annee_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Scolarite extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "eleve_id")
    private Eleve eleve;

    @ManyToOne(optional = false)
    @JoinColumn(name = "annee_id")
    private AnneeScolaire annee;

    /** Classe suivie pendant l'année. */
    @ManyToOne
    private Classe classe;

    private Double moyenneAnnuelle;
    private Integer rang;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private DecisionFinAnnee decision;

    /** Classe de l'année suivante (admis, redoublant, orienté). */
    @ManyToOne
    private Classe classeSuivante;
}
