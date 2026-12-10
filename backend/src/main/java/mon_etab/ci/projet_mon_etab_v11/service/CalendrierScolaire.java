package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Calendrier de l'année scolaire en cours : périodes (trimestres ou semestres), dates et verrouillages.
 * Copie en mémoire de l'année « en cours » enregistrée en base (rechargée par {@link AnneeScolaireService}) ;
 * tant qu'aucune année n'est enregistrée, découpage par défaut septembre–décembre / janvier–mars / avril–juin.
 * Accessible dans les gabarits : {@code ${@calendrierScolaire.libelleAnnee}}.
 */
@Component
public class CalendrierScolaire {

    public record Periode(int ordre, String libelle, LocalDate debut, LocalDate fin, boolean verrouillee) {
        public Trimestre trimestre() {
            return Trimestre.values()[ordre - 1];
        }
    }

    public record Annee(Long id, String libelle, LocalDate debut, LocalDate fin, DecoupageAnnee decoupage, List<Periode> periodes) {}

    private volatile Annee annee = parDefaut(LocalDate.now());

    /** Année par défaut contenant la date : septembre → août, trois trimestres. */
    public static Annee parDefaut(LocalDate date) {
        int rentree = Trimestre.anneeScolaire(date);
        List<Periode> periodes = new ArrayList<>();
        for (Trimestre t : Trimestre.values()) {
            LocalDate[] p = t.periode(rentree);
            periodes.add(new Periode(t.ordinal() + 1, DecoupageAnnee.TRIMESTRES.libellePeriode(t.ordinal() + 1), p[0], p[1], false));
        }
        return new Annee(null, rentree + "-" + (rentree + 1), LocalDate.of(rentree, 9, 1), LocalDate.of(rentree + 1, 8, 31),
                DecoupageAnnee.TRIMESTRES, List.copyOf(periodes));
    }

    void definir(Annee nouvelle) {
        this.annee = nouvelle;
    }

    public Annee getAnnee() {
        return annee;
    }

    public String getLibelleAnnee() {
        return annee.libelle();
    }

    public List<Periode> getPeriodes() {
        return annee.periodes();
    }

    public int getNombrePeriodes() {
        return annee.periodes().size();
    }

    /** « trimestre » ou « semestre ». */
    public String getNomPeriode() {
        return annee.decoupage().getPeriode();
    }

    public boolean dansAnnee(LocalDate date) {
        return date != null && !date.isBefore(annee.debut()) && !date.isAfter(annee.fin());
    }

    /** Période de l'année en cours contenant la date ; null si la date est hors de l'année en cours. */
    public Trimestre periodeDe(LocalDate date) {
        Periode p = periodeContenant(date);
        return p == null ? null : p.trimestre();
    }

    /** Période contenant la date (les vacances entre deux périodes comptent dans la précédente). */
    public Periode periodeContenant(LocalDate date) {
        if (!dansAnnee(date)) {
            return null;
        }
        Periode trouvee = annee.periodes().isEmpty() ? null : annee.periodes().get(0);
        for (Periode p : annee.periodes()) {
            if (!date.isBefore(p.debut())) {
                trouvee = p;
            }
        }
        return trouvee;
    }

    /** Période en cours aujourd'hui (la première avant la rentrée, la dernière après la fin d'année). */
    public Periode getPeriodeCourante() {
        LocalDate auj = LocalDate.now();
        Periode p = periodeContenant(auj);
        if (p != null) {
            return p;
        }
        return auj.isBefore(annee.debut()) ? annee.periodes().get(0) : annee.periodes().get(annee.periodes().size() - 1);
    }

    public Trimestre trimestreCourant() {
        return getPeriodeCourante().trimestre();
    }

    /** Période de rang donné, ou null si l'année en compte moins (ex. 3e période d'une année en semestres). */
    public Periode periode(Trimestre t) {
        int i = t.ordinal();
        return i < annee.periodes().size() ? annee.periodes().get(i) : null;
    }

    /** Bornes [début, fin] de la période ; une période inexistante a des bornes vides (début après fin). */
    public LocalDate[] bornes(Trimestre t) {
        Periode p = periode(t);
        return p == null ? new LocalDate[]{annee.fin().plusDays(1), annee.fin()} : new LocalDate[]{p.debut(), p.fin()};
    }

    public String libelle(Trimestre t) {
        Periode p = periode(t);
        return p == null ? "" : p.libelle();
    }

    /**
     * Notes non modifiables à cette date : évaluation d'une année précédente (déjà clôturée)
     * ou d'une période verrouillée par la direction.
     */
    public boolean estVerrouillee(LocalDate date) {
        if (date == null) {
            return false;
        }
        if (date.isBefore(annee.debut())) {
            return annee.id() != null;
        }
        Periode p = periodeContenant(date);
        return p != null && p.verrouillee();
    }
}
