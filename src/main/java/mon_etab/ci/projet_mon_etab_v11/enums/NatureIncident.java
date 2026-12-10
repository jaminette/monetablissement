package mon_etab.ci.projet_mon_etab_v11.enums;

/** Nature d'un incident de discipline. */
public enum NatureIncident {
    COMPORTEMENT("Comportement en classe"),
    INSOLENCE("Insolence"),
    TRAVAIL("Travail non fait"),
    FRAUDE("Fraude"),
    VIOLENCE("Violence"),
    DEGRADATION("Dégradation"),
    TENUE("Tenue non conforme"),
    TELEPHONE("Téléphone"),
    AUTRE("Autre");

    private final String libelle;

    NatureIncident(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
