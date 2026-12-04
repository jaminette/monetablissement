package mon_etab.ci.projet_mon_etab_v11.enums;

public enum AbsenceStatus {
    PENDING("En attente"),
    JUSTIFIED("Justifiée"),
    UNJUSTIFIED("Non justifiée");

    private final String displayName;

    AbsenceStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}