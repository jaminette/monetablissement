package mon_etab.ci.projet_mon_etab_v11.enums;

public enum UserRole {
    STUDENT("Élève"),
    TEACHER("Enseignant"),
    PARENT("Parent"),
    ADMIN("Dirigeant"),
    STAFF("Personnel administratif"),
    /** Administrateur de la plateforme : gère les établissements, pas leurs données scolaires. */
    SUPER_ADMIN("Administrateur plateforme");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}