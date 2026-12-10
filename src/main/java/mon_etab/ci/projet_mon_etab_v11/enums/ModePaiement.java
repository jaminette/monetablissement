package mon_etab.ci.projet_mon_etab_v11.enums;

/** Moyen de paiement d'un encaissement. */
public enum ModePaiement {
    ESPECES("Espèces"),
    MOBILE_MONEY("Mobile Money"),
    VIREMENT("Virement"),
    CHEQUE("Chèque"),
    BANQUE_EN_LIGNE("Paiement en ligne");

    private final String libelle;

    ModePaiement(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
