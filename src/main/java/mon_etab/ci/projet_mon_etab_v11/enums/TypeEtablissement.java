package mon_etab.ci.projet_mon_etab_v11.enums;

/** Type d'établissement : adapte le vocabulaire (élèves / étudiants) et rend les filières obligatoires dans le supérieur. */
public enum TypeEtablissement {
    PRIMAIRE("École primaire", false),
    SECONDAIRE("Collège / lycée", false),
    SUPERIEUR("Université / grande école", true),
    PROFESSIONNEL("Formation professionnelle (BTS, CAP…)", true);

    private final String libelle;
    private final boolean filieresObligatoires;

    TypeEtablissement(String libelle, boolean filieresObligatoires) {
        this.libelle = libelle;
        this.filieresObligatoires = filieresObligatoires;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Dans le supérieur et le professionnel, chaque classe appartient à une filière. */
    public boolean isFilieresObligatoires() {
        return filieresObligatoires;
    }
}
