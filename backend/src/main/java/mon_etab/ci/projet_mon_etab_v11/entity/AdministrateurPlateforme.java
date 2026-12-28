package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Administrateur de la plateforme Smart Academy (rôle SUPER_ADMIN). Il crée, suspend et suit les établissements
 * depuis le back-office ; il n'a pas accès aux espaces des établissements. Il n'appartient à aucun établissement
 * (etablissement_id = 0, la plateforme).
 */
@Entity
@Table(name = "administrateurs_plateforme")
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public class AdministrateurPlateforme extends Utilisateur {
}
