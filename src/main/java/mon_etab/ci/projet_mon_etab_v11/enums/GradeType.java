package mon_etab.ci.projet_mon_etab_v11.enums;

public enum GradeType {
    HOMEWORK("Devoir"),
    TEST("Contrôle"),
    EXAM("Examen"),
    PARTICIPATION("Participation"),
    PROJECT("Projet");

    private final String displayName;

    GradeType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}