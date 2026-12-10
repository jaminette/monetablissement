package mon_etab.ci.projet_mon_etab_v11.enums;

import java.util.EnumSet;
import java.util.Set;

/** Fonction d'un membre du personnel administratif, avec les accès proposés par défaut. */
public enum FonctionPersonnel {
    CENSEUR("Censeur / directeur des études", EnumSet.of(ModuleAcces.PILOTAGE, ModuleAcces.ELEVES, ModuleAcces.PEDAGOGIE, ModuleAcces.VIE_SCOLAIRE)),
    SECRETAIRE("Secrétaire", EnumSet.of(ModuleAcces.ELEVES, ModuleAcces.PEDAGOGIE)),
    ECONOME("Économe / comptable", EnumSet.of(ModuleAcces.FINANCES)),
    EDUCATEUR("Éducateur / surveillant", EnumSet.of(ModuleAcces.VIE_SCOLAIRE, ModuleAcces.ELEVES)),
    RESPONSABLE_RH("Responsable du personnel", EnumSet.of(ModuleAcces.PERSONNEL)),
    AUTRE("Autre", EnumSet.noneOf(ModuleAcces.class));

    private final String libelle;
    private final Set<ModuleAcces> modulesParDefaut;

    FonctionPersonnel(String libelle, Set<ModuleAcces> modulesParDefaut) {
        this.libelle = libelle;
        this.modulesParDefaut = modulesParDefaut;
    }

    public String getLibelle() {
        return libelle;
    }

    public Set<ModuleAcces> getModulesParDefaut() {
        return EnumSet.copyOf(modulesParDefaut.isEmpty() ? EnumSet.noneOf(ModuleAcces.class) : modulesParDefaut);
    }
}
