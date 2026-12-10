package mon_etab.ci.projet_mon_etab_v11.controller;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Export CSV du journal : séparateurs neutralisés, formules de tableur désamorcées. */
class ExportCsvTest {

    @Test
    void champsCsvNeutralises() {
        assertThat(DirigeantJournalController.c("=SOMME(A1)")).isEqualTo("'=SOMME(A1)");
        assertThat(DirigeantJournalController.c("+33")).isEqualTo("'+33");
        assertThat(DirigeantJournalController.c("a;b")).isEqualTo("\"a;b\"");
        assertThat(DirigeantJournalController.c("dit \"oui\"")).isEqualTo("\"dit \"\"oui\"\"\"");
        assertThat(DirigeantJournalController.c("ligne\nsuivante")).isEqualTo("ligne suivante");
        assertThat(DirigeantJournalController.c(null)).isEmpty();
    }
}
