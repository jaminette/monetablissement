package mon_etab.ci.projet_mon_etab_v11.enums;

/** Cycle de vie d'une année scolaire : une seule année est « en cours » à la fois. */
public enum StatutAnnee {
    EN_PREPARATION("En préparation"),
    EN_COURS("En cours"),
    CLOTUREE("Clôturée");

    private final String libelle;

    StatutAnnee(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
