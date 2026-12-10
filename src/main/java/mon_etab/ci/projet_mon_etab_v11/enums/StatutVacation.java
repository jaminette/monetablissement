package mon_etab.ci.projet_mon_etab_v11.enums;

public enum StatutVacation {
    A_VALIDER("À valider"),
    VALIDEE("Validée"),
    PAYEE("Payée");

    private final String libelle;

    StatutVacation(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
