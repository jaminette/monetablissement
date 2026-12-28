package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

/** Formule d'abonnement à la plateforme (prix fixe par mois, en FCFA). Donnée de la plateforme. */
@Entity
@Table(name = "formules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Formule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nom;

    @Column(length = 500)
    private String description;

    /** Prix d'un mois ; une facture trimestrielle ou annuelle vaut 3 ou 12 mois. */
    private long prixMensuel;

    /** Proposée pour les nouveaux abonnements (les abonnements en cours la gardent). */
    @Builder.Default
    private boolean active = true;
}
