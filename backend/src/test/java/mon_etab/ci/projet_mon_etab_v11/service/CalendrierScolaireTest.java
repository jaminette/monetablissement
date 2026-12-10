package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalendrierScolaireTest {

    private static LocalDate d(String s) {
        return LocalDate.parse(s);
    }

    private final CalendrierScolaire calendrier = new CalendrierScolaire();

    @Test
    void parDefautTroisTrimestresDeSeptembreAAout() {
        calendrier.definir(CalendrierScolaire.parDefaut(d("2027-02-10")));
        assertThat(calendrier.getLibelleAnnee()).isEqualTo("2026-2027");
        assertThat(calendrier.periodeDe(d("2026-09-01"))).isEqualTo(Trimestre.TRIMESTRE1);
        assertThat(calendrier.periodeDe(d("2027-01-15"))).isEqualTo(Trimestre.TRIMESTRE2);
        assertThat(calendrier.periodeDe(d("2027-07-10"))).isEqualTo(Trimestre.TRIMESTRE3); // vacances : dernière période
        assertThat(calendrier.periodeDe(d("2026-06-10"))).isNull();                       // année précédente
        assertThat(calendrier.estVerrouillee(d("2026-06-10"))).isFalse();                  // pas encore d'année enregistrée
    }

    @Test
    void semestresEtVerrouillage() {
        calendrier.definir(new CalendrierScolaire.Annee(1L, "2026-2027", d("2026-09-07"), d("2027-07-31"), DecoupageAnnee.SEMESTRES, List.of(
                new CalendrierScolaire.Periode(1, "1er semestre", d("2026-09-07"), d("2027-01-31"), true),
                new CalendrierScolaire.Periode(2, "2e semestre", d("2027-02-08"), d("2027-07-31"), false))));

        assertThat(calendrier.getNombrePeriodes()).isEqualTo(2);
        assertThat(calendrier.periodeDe(d("2027-02-03"))).isEqualTo(Trimestre.TRIMESTRE1); // vacances entre semestres
        assertThat(calendrier.periodeDe(d("2027-03-01"))).isEqualTo(Trimestre.TRIMESTRE2);
        assertThat(calendrier.periode(Trimestre.TRIMESTRE3)).isNull();
        assertThat(calendrier.estVerrouillee(d("2026-11-02"))).isTrue();   // 1er semestre verrouillé
        assertThat(calendrier.estVerrouillee(d("2027-03-01"))).isFalse();
        assertThat(calendrier.estVerrouillee(d("2026-05-01"))).isTrue();   // année clôturée
    }
}
