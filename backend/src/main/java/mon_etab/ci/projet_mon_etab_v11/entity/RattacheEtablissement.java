package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.TenantId;

/**
 * Donnée appartenant à un établissement.
 * <p>
 * Hibernate remplit {@code etablissement_id} à l'enregistrement avec l'établissement de l'utilisateur connecté
 * et ajoute ce critère à toutes les lectures (requêtes et chargements par identifiant) : un établissement ne
 * voit jamais les données d'un autre. L'établissement courant est donné par
 * {@link mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant}.
 */
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public abstract class RattacheEtablissement {

    /**
     * Hibernate crée cette colonne NOT NULL ; la valeur par défaut 1 permet de l'ajouter à une table qui a déjà
     * des lignes (PostgreSQL les rattache alors à l'établissement n° 1). Hibernate donne toujours la valeur.
     */
    @TenantId
    @Column(name = "etablissement_id", columnDefinition = "bigint default 1")
    private Long etablissementId;
}
