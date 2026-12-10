package mon_etab.ci.projet_mon_etab_v11.enums;

import java.time.LocalDate;

/**
 * Trimestres de l'année scolaire :
 * T1 = septembre → décembre, T2 = janvier → mars, T3 = avril → août.
 */
public enum Trimestre {
    TRIMESTRE1,
    TRIMESTRE2,
    TRIMESTRE3;

    /** Trimestre auquel appartient une date. */
    public static Trimestre fromDate(LocalDate date) {
        int mois = date.getMonthValue();
        if (mois >= 9) {
            return TRIMESTRE1;
        }
        if (mois <= 3) {
            return TRIMESTRE2;
        }
        return TRIMESTRE3;
    }

    /** Année civile de la rentrée scolaire contenant la date (ex. 2027-02-10 → 2026). */
    public static int anneeScolaire(LocalDate date) {
        return date.getMonthValue() >= 9 ? date.getYear() : date.getYear() - 1;
    }

    /** Bornes [début, fin] du trimestre pour l'année scolaire qui commence en septembre de {@code anneeRentree}. */
    public LocalDate[] periode(int anneeRentree) {
        return switch (this) {
            case TRIMESTRE1 -> new LocalDate[]{LocalDate.of(anneeRentree, 9, 1), LocalDate.of(anneeRentree, 12, 31)};
            case TRIMESTRE2 -> new LocalDate[]{LocalDate.of(anneeRentree + 1, 1, 1), LocalDate.of(anneeRentree + 1, 3, 31)};
            case TRIMESTRE3 -> new LocalDate[]{LocalDate.of(anneeRentree + 1, 4, 1), LocalDate.of(anneeRentree + 1, 6, 30)};
        };
    }
}
