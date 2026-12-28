package mon_etab.ci.projet_mon_etab_v11.enums;

/** Rythme de facturation d'un établissement par la plateforme. */
public enum Periodicite {
    MENSUEL("Mensuel", 1),
    TRIMESTRIEL("Trimestriel", 3),
    ANNUEL("Annuel", 12);

    private final String libelle;
    private final int mois;

    Periodicite(String libelle, int mois) {
        this.libelle = libelle;
        this.mois = mois;
    }

    public String getLibelle() {
        return libelle;
    }

    public int getMois() {
        return mois;
    }
}
