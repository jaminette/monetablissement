package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import mon_etab.ci.projet_mon_etab_v11.enums.FonctionPersonnel;
import mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/** Personnel administratif (censeur, secrétaire, économe, éducateur…) : accès limité à certains domaines de l'espace Direction. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@org.hibernate.annotations.Filter(name = Utilisateur.FILTRE, condition = Utilisateur.CONDITION, deduceAliasInjectionPoints = false,
        aliases = @org.hibernate.annotations.SqlFragmentAlias(alias = "t", table = "personnel"))
public class Personnel extends Utilisateur {

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private FonctionPersonnel fonction;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "personnel_modules", joinColumns = @JoinColumn(name = "personnel_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "module", length = 30)
    @lombok.Builder.Default
    private Set<ModuleAcces> modules = EnumSet.noneOf(ModuleAcces.class);

    /** Compte désactivé : la connexion est refusée. */
    @lombok.Builder.Default
    private boolean actif = true;

    private LocalDate dateEmbauche;
}
