package mon_etab.ci.projet_mon_etab_v11.enums;

/** Découpage de l'année en périodes d'évaluation. */
public enum DecoupageAnnee {
    TRIMESTRES("Trimestres", "trimestre", 3),
    SEMESTRES("Semestres", "semestre", 2);

    private final String libelle;
    private final String periode;
    private final int nombre;

    DecoupageAnnee(String libelle, String periode, int nombre) {
        this.libelle = libelle;
        this.periode = periode;
        this.nombre = nombre;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Nom d'une période (« trimestre », « semestre »). */
    public String getPeriode() {
        return periode;
    }

    public int getNombre() {
        return nombre;
    }

    /** « 1er trimestre », « 2e semestre »… */
    public String libellePeriode(int ordre) {
        return (ordre == 1 ? "1er " : ordre + "e ") + periode;
    }
}
