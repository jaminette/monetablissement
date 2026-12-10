package mon_etab.ci.projet_mon_etab_v11.enums;

/** Vocabulaire des mentions portées sur le bulletin. */
public enum StyleMention {
    DISTINCTIONS("Tableau d'honneur, Encouragements, Félicitations"),
    MENTIONS("Passable, Assez bien, Bien, Très bien");

    private final String libelle;

    StyleMention(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
