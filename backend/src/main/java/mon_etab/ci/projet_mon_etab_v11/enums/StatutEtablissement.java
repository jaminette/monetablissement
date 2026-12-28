package mon_etab.ci.projet_mon_etab_v11.enums;

/** État d'un établissement sur la plateforme : un établissement suspendu ne peut plus se connecter. */
public enum StatutEtablissement {
    ACTIF("Actif"),
    SUSPENDU("Suspendu");

    private final String libelle;

    StatutEtablissement(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
