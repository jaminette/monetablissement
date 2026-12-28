package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.Distinction;

import java.time.LocalDateTime;

/** Décision du conseil de classe pour un élève et une période : distinction et appréciation du bulletin. */
@Entity
@Table(name = "avis_conseil", uniqueConstraints = @UniqueConstraint(columnNames = {"eleve_id", "annee_id", "periode"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvisConseil extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "eleve_id")
    private Eleve eleve;

    @ManyToOne(optional = false)
    @JoinColumn(name = "annee_id")
    private AnneeScolaire annee;

    /** Ordre de la période (1, 2, 3). */
    @Column(nullable = false)
    private int periode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Distinction distinction;

    @Column(length = 400)
    private String appreciation;

    private LocalDateTime decideLe;
}
