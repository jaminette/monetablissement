package mon_etab.ci.projet_mon_etab_v11.enums;

/** Suite donnée à un incident. */
public enum Sanction {
    RAPPEL("Rappel à l'ordre"),
    TRAVAIL_SUPPLEMENTAIRE("Travail supplémentaire"),
    CONSIGNE("Consigne (heures de retenue)"),
    AVERTISSEMENT("Avertissement"),
    BLAME("Blâme"),
    EXCLUSION_TEMPORAIRE("Exclusion temporaire"),
    CONSEIL_DISCIPLINE("Convocation au conseil de discipline"),
    SANS_SUITE("Sans suite");

    private final String libelle;

    Sanction(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
