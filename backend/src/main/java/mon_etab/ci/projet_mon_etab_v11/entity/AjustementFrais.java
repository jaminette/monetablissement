package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

/** Situation particulière d'un élève pour un frais : remise / bourse, ou abonnement à un frais facultatif. */
@Entity
@Table(name = "ajustements_frais", uniqueConstraints = @UniqueConstraint(columnNames = {"eleve_id", "frais_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AjustementFrais extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "eleve_id")
    private Eleve eleve;

    @ManyToOne(optional = false)
    @JoinColumn(name = "frais_id")
    private Frais frais;

    /** Montant retiré du frais (remise, bourse, exonération totale = montant du frais). */
    private long remise;

    @Column(length = 120)
    private String motif;

    /** Pour un frais facultatif : l'élève y est abonné. */
    private boolean souscrit;
}
