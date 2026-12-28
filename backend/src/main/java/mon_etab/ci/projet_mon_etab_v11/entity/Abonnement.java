package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.Periodicite;

import java.time.LocalDate;

/** Abonnement d'un établissement à la plateforme (un seul par établissement). Donnée de la plateforme. */
@Entity
@Table(name = "abonnements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Abonnement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "etablissement_id", unique = true)
    private Etablissement etablissement;

    @ManyToOne(optional = false)
    private Formule formule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Periodicite periodicite;

    @Column(nullable = false)
    private LocalDate dateDebut;

    /** Début de la prochaine période à facturer. */
    @Column(nullable = false)
    private LocalDate prochaineFacture;

    /** Résilié : plus aucune facture n'est émise. */
    @Builder.Default
    private boolean actif = true;
}
