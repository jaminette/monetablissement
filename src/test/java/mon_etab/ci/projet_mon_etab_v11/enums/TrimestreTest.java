package mon_etab.ci.projet_mon_etab_v11.enums;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TrimestreTest {

    @ParameterizedTest
    @CsvSource({
            "2026-09-01, TRIMESTRE1",
            "2026-12-31, TRIMESTRE1",
            "2027-01-01, TRIMESTRE2",
            "2027-03-31, TRIMESTRE2",
            "2027-04-01, TRIMESTRE3",
            "2027-06-30, TRIMESTRE3",
    })
    void fromDate(LocalDate date, Trimestre attendu) {
        assertThat(Trimestre.fromDate(date)).isEqualTo(attendu);
    }

    @Test
    void anneeScolaireCommenceEnSeptembre() {
        assertThat(Trimestre.anneeScolaire(LocalDate.of(2026, 9, 1))).isEqualTo(2026);
        assertThat(Trimestre.anneeScolaire(LocalDate.of(2027, 2, 10))).isEqualTo(2026);
        assertThat(Trimestre.anneeScolaire(LocalDate.of(2026, 8, 31))).isEqualTo(2025);
    }

    @Test
    void periodeCouvreLesBonnesDates() {
        assertThat(Trimestre.TRIMESTRE1.periode(2026))
                .containsExactly(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 31));
        assertThat(Trimestre.TRIMESTRE2.periode(2026))
                .containsExactly(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 31));
        assertThat(Trimestre.TRIMESTRE3.periode(2026))
                .containsExactly(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 6, 30));
    }

    @Test
    void chaqueDateDUnePeriodeAppartientASonTrimestre() {
        for (Trimestre t : Trimestre.values()) {
            LocalDate[] p = t.periode(2026);
            assertThat(Trimestre.fromDate(p[0])).isEqualTo(t);
            assertThat(Trimestre.fromDate(p[1])).isEqualTo(t);
        }
    }
}
