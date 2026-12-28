package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Clés PayDunya d'un établissement : les paiements en ligne de ses familles arrivent sur son propre compte.
 * Donnée de la plateforme (saisie dans le back-office), lue par {@link mon_etab.ci.projet_mon_etab_v11.service.PaydunyaService}.
 */
@Entity
@Table(name = "comptes_paydunya")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComptePaydunya {

    /** Identifiant de l'établissement. */
    @Id
    @Column(name = "etablissement_id")
    private Long etablissementId;

    @Column(name = "master_key", nullable = false, length = 200)
    private String masterKey;

    @Column(name = "private_key", nullable = false, length = 200)
    private String privateKey;

    @Column(nullable = false, length = 200)
    private String token;

    /** Production (live) ou test (sandbox). */
    private boolean production;

    private LocalDateTime modifieLe;
}
