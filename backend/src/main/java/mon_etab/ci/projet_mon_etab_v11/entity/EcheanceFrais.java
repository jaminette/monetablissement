package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Tranche d'un frais : montant et date limite de paiement. */
@Entity
@Table(name = "echeances_frais")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EcheanceFrais extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Frais frais;

    private int ordre;

    @Column(nullable = false, length = 60)
    private String libelle;

    @Column(nullable = false)
    private long montant;

    @Column(nullable = false)
    private LocalDate dateLimite;
}
