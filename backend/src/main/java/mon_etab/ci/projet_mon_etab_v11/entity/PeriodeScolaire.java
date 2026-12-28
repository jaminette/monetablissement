package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Période d'évaluation (trimestre ou semestre) d'une année scolaire. */
@Entity
@Table(name = "periodes_scolaires", uniqueConstraints = @UniqueConstraint(columnNames = {"annee_id", "ordre"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PeriodeScolaire extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "annee_id")
    private AnneeScolaire annee;

    /** 1, 2 ou 3 : correspond au Trimestre (TRIMESTRE1…) utilisé pour les notes. */
    @Column(nullable = false)
    private int ordre;

    @Column(nullable = false, length = 40)
    private String libelle;

    @Column(nullable = false)
    private LocalDate dateDebut;

    @Column(nullable = false)
    private LocalDate dateFin;

    /** Période close : les notes ne peuvent plus être saisies ni modifiées. */
    private boolean verrouillee;
}
