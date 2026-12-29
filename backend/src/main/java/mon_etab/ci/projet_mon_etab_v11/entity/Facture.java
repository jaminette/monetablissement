package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Facture de la plateforme à un établissement, pour une période de son abonnement. Donnée de la plateforme. */
@Entity
@Table(name = "factures_plateforme", indexes = @Index(columnList = "etablissement_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Facture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Numéro (ex. F2026-000012), donné après l'enregistrement. */
    @Column(unique = true, length = 20)
    private String numero;

    @ManyToOne(optional = false)
    @JoinColumn(name = "etablissement_id")
    private Etablissement etablissement;

    /** Libellé figé à l'émission (la formule peut changer ensuite). */
    @Column(nullable = false, length = 200)
    private String libelle;

    @Column(nullable = false)
    private LocalDate periodeDebut;

    @Column(nullable = false)
    private LocalDate periodeFin;

    private long montant;

    @Column(nullable = false)
    private LocalDate emiseLe;

    @Column(nullable = false)
    private LocalDate echeance;

    private boolean annulee;

    @Column(length = 300)
    private String motifAnnulation;

    private LocalDateTime annuleeLe;

    /** Dernière relance envoyée à la main. */
    private LocalDateTime relanceeLe;

    @OneToMany(mappedBy = "facture", cascade = CascadeType.ALL)
    @OrderBy("date asc, id asc")
    @Builder.Default
    private List<PaiementPlateforme> paiements = new ArrayList<>();

    public long paye() {
        return paiements.stream().mapToLong(PaiementPlateforme::getMontant).sum();
    }
}
