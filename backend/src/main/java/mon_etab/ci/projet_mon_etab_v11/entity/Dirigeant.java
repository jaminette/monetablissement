package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.experimental.SuperBuilder;

/*
@Entity
@Getter
@Setter
@NoArgsConstructor  // indispensable pour JPA
@AllArgsConstructor  // utile pour tests ou initialisation complète
@SuperBuilder       // builder compatible avec la superclasse
public class Dirigeant extends Utilisateur {
    // Accès aux statistiques via les services
} */

@Entity
@Getter
@Setter
@NoArgsConstructor  // indispensable pour JPA
@SuperBuilder       // builder compatible avec la superclasse
@org.hibernate.annotations.Filter(name = Utilisateur.FILTRE, condition = Utilisateur.CONDITION, deduceAliasInjectionPoints = false,
        aliases = @org.hibernate.annotations.SqlFragmentAlias(alias = "t", table = "dirigeant"))
public class Dirigeant extends Utilisateur {
    // Accès aux statistiques via les services
}

