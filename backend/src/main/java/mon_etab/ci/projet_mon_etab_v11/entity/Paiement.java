package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;

import java.time.LocalDateTime;

/** Encaissement d'un paiement de frais. Un paiement n'est jamais supprimé : il peut être annulé (motif conservé). */
@Entity
@Table(name = "paiements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Paiement extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Numéro de reçu (ex. R2026-000042). */
    @Column(unique = true, length = 20)
    private String numero;

    @ManyToOne(optional = false)
    private Eleve eleve;

    @ManyToOne(optional = false)
    private AnneeScolaire annee;

    /** Frais visé ; null = réparti automatiquement sur les échéances les plus anciennes. */
    @ManyToOne
    private Frais frais;

    @Column(nullable = false)
    private long montant;

    @Column(nullable = false)
    private LocalDateTime datePaiement;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ModePaiement mode;

    /** Référence de transaction (Mobile Money, virement, chèque…). */
    @Column(length = 80)
    private String reference;

    @Column(length = 120)
    private String payeur;

    @Column(length = 120)
    private String encaissePar;

    private boolean annule;

    @Column(length = 200)
    private String motifAnnulation;

    private LocalDateTime annuleLe;

    /** Paiement en ligne confirmé : identifiant de l'alerte bancaire d'origine (évite les doublons). */
    @Column(unique = true)
    private Long alerteId;
}
