package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Paiement d'une facture de la plateforme, enregistré à la main (virement, Mobile Money, espèces…). */
@Entity
@Table(name = "paiements_plateforme")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaiementPlateforme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Numéro du reçu (ex. RP2026-000007). */
    @Column(unique = true, length = 20)
    private String recu;

    @ManyToOne(optional = false)
    private Facture facture;

    private long montant;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModePaiement mode;

    @Column(length = 100)
    private String reference;

    @Column(length = 300)
    private String note;

    @Column(length = 150)
    private String enregistrePar;

    private LocalDateTime enregistreLe;
}
