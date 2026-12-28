package mon_etab.ci.projet_mon_etab_v11.enums;

/** Domaine d'une ligne du journal des actions. */
public enum DomaineJournal {
    CONNEXION("Connexions", "fa-right-to-bracket"),
    COMPTES("Comptes et accès", "fa-user-shield"),
    FINANCES("Finances", "fa-coins"),
    NOTES("Notes et évaluations", "fa-pen-to-square"),
    SCOLARITE("Années, bulletins, passage", "fa-calendar-days"),
    VIE_SCOLAIRE("Vie scolaire", "fa-scale-balanced"),
    PERSONNEL("Personnel et vacations", "fa-business-time"),
    PARAMETRES("Paramètres", "fa-gear"),
    SYSTEME("Système", "fa-server"),
    PLATEFORME("Plateforme et établissements", "fa-building-columns");

    private final String libelle;
    private final String icone;

    DomaineJournal(String libelle, String icone) {
        this.libelle = libelle;
        this.icone = icone;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getIcone() {
        return icone;
    }
}
