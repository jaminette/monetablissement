package mon_etab.ci.projet_mon_etab_v11.enums;

/** Décision de fin d'année pour un élève (conseil de classe / délibération). */
public enum DecisionFinAnnee {
    ADMIS("Admis(e)", true),
    REDOUBLE("Redouble", true),
    ORIENTE("Orienté(e)", true),
    DIPLOME("Fin de cycle", false),
    EXCLU("Exclu(e)", false),
    DEPART("Quitte l'établissement", false);

    private final String libelle;
    /** L'élève reste inscrit l'année suivante (dans une classe). */
    private final boolean resteInscrit;

    DecisionFinAnnee(String libelle, boolean resteInscrit) {
        this.libelle = libelle;
        this.resteInscrit = resteInscrit;
    }

    public String getLibelle() {
        return libelle;
    }

    public boolean isResteInscrit() {
        return resteInscrit;
    }
}
