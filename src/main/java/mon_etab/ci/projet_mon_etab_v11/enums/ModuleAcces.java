package mon_etab.ci.projet_mon_etab_v11.enums;

import java.util.List;

/**
 * Domaine de l'espace Direction ouvert à un membre du personnel administratif.
 * Chaque domaine couvre des chemins ; la sécurité accorde l'autorité « MODULE_<nom> ».
 * Les paramètres et la gestion du personnel restent réservés au chef d'établissement.
 */
public enum ModuleAcces {
    PILOTAGE("Tableau de bord et statistiques", "fa-chart-pie",
            List.of("/dirigeant/dashboard/**", "/dirigeant/statistiques/**")),
    ELEVES("Élèves, parents, inscriptions et cartes", "fa-user-graduate",
            List.of("/dirigeant/eleves/**", "/dirigeant/parents/**", "/dirigeant/inscriptions/**", "/dirigeant/classes/*/cartes/**")),
    PEDAGOGIE("Classes, cours, bulletins, années et barème", "fa-book-open",
            List.of("/dirigeant/classes/**", "/dirigeant/filieres/**", "/dirigeant/matieres/**", "/dirigeant/cours/**", "/dirigeant/bulletins/**",
                    "/dirigeant/annees/**", "/dirigeant/bareme/**", "/dirigeant/ues/**", "/dirigeant/conseil/**")),
    VIE_SCOLAIRE("Discipline et cahiers de textes", "fa-scale-balanced",
            List.of("/dirigeant/discipline/**", "/dirigeant/cahier/**")),
    FINANCES("Scolarité, caisse et banque", "fa-coins",
            List.of("/dirigeant/scolarite/**", "/dirigeant/banque/**")),
    PERSONNEL("Enseignants et vacations", "fa-chalkboard-user",
            List.of("/dirigeant/enseignants/**", "/dirigeant/vacations/**"));

    private final String libelle;
    private final String icone;
    private final List<String> chemins;

    ModuleAcces(String libelle, String icone, List<String> chemins) {
        this.libelle = libelle;
        this.icone = icone;
        this.chemins = chemins;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getIcone() {
        return icone;
    }

    public List<String> getChemins() {
        return chemins;
    }

    /** Première page du domaine. */
    public String getAccueil() {
        return chemins.get(0).replace("/**", "");
    }

    public String autorite() {
        return "MODULE_" + name();
    }
}
