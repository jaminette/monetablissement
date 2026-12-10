package mon_etab.ci.projet_mon_etab_v11.enums;

/** Distinction ou sanction décidée par le conseil de classe. */
public enum Distinction {
    FELICITATIONS("Félicitations"),
    ENCOURAGEMENTS("Encouragements"),
    TABLEAU_HONNEUR("Tableau d'honneur"),
    AUCUNE("Aucune"),
    AVERTISSEMENT_TRAVAIL("Avertissement travail"),
    AVERTISSEMENT_CONDUITE("Avertissement conduite"),
    BLAME_TRAVAIL("Blâme travail"),
    BLAME_CONDUITE("Blâme conduite");

    private final String libelle;

    Distinction(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
