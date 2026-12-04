package mon_etab.ci.projet_mon_etab_v11.enums;

public enum AbsenceType {
    ABSENCE("Absence"),
    LATE("Retard");

    private final String displayName;

    AbsenceType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}