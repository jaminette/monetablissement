package mon_etab.ci.projet_mon_etab_v11.enums;

/** Nature d'un frais demandé aux familles. */
public enum TypeFrais {
    INSCRIPTION("Inscription"),
    SCOLARITE("Scolarité"),
    CANTINE("Cantine"),
    TRANSPORT("Transport"),
    TENUE("Tenue"),
    FOURNITURES("Fournitures"),
    EXAMEN("Examen"),
    AUTRE("Autre");

    private final String libelle;

    TypeFrais(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
