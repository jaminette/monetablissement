package mon_etab.ci.projet_mon_etab_v11.enums;

/** Calcul de la moyenne générale. */
public enum SystemeNotation {
    MOYENNES("Moyenne pondérée par les coefficients"),
    CREDITS("Unités d'enseignement et crédits (LMD)");

    private final String libelle;

    SystemeNotation(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
