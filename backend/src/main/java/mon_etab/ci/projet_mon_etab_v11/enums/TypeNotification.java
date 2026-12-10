package mon_etab.ci.projet_mon_etab_v11.enums;

/** Nature d'une notification (détermine son icône et ses canaux d'envoi). */
public enum TypeNotification {
    ABSENCE("Absence"),
    NOTE("Notes"),
    DEVOIR("Devoirs"),
    DISCIPLINE("Discipline"),
    PAIEMENT("Paiement"),
    RELANCE("Relance"),
    BULLETIN("Bulletin"),
    INFO("Information");

    private final String libelle;

    TypeNotification(String libelle) {
        this.libelle = libelle;
    }

    /** Icône Font Awesome de la notification. */
    public String getIcone() {
        return switch (this) {
            case ABSENCE -> "fa-user-clock";
            case NOTE -> "fa-star-half-stroke";
            case DEVOIR -> "fa-book";
            case DISCIPLINE -> "fa-scale-balanced";
            case PAIEMENT -> "fa-receipt";
            case RELANCE -> "fa-bell";
            case BULLETIN -> "fa-file-lines";
            default -> "fa-circle-info";
        };
    }

    /** Demande une action du destinataire (justifier, faire, payer, sanctionner). */
    public boolean isATraiter() {
        return this == ABSENCE || this == DEVOIR || this == RELANCE || this == DISCIPLINE;
    }

    public String getLibelle() {
        return libelle;
    }
}
