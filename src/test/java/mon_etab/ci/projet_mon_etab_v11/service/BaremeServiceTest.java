package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.enums.StyleMention;
import mon_etab.ci.projet_mon_etab_v11.enums.SystemeNotation;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BaremeServiceTest {

    private static BaremeService.Regles regles(TypeEtablissement t) {
        return ConseilEtSmsTest.regles(t);
    }

    @Test
    void baremesRecommandesParNiveau() {
        var primaire = BaremeService.recommande(TypeEtablissement.PRIMAIRE);
        assertThat(primaire.getEchelle()).isEqualTo(10);
        assertThat(primaire.getSeuilAdmission()).isEqualTo(5);
        var sup = BaremeService.recommande(TypeEtablissement.SUPERIEUR);
        assertThat(sup.getSysteme()).isEqualTo(SystemeNotation.CREDITS);
        assertThat(sup.getStyleMention()).isEqualTo(StyleMention.MENTIONS);
        assertThat(sup.isAfficherRang()).isFalse();
        assertThat(sup.isCompensation()).isTrue();
        assertThat(BaremeService.recommande(TypeEtablissement.PROFESSIONNEL).getStyleMention()).isEqualTo(StyleMention.MENTIONS);
        assertThat(BaremeService.recommande(null).getEchelle()).isEqualTo(20);
    }

    @Test
    void mentionsEtConversions() {
        var sec = regles(TypeEtablissement.SECONDAIRE);
        assertThat(sec.mention(16.0)).isEqualTo("Félicitations");
        assertThat(sec.mention(12.5)).isEqualTo("Tableau d'honneur");
        assertThat(sec.mention(9.0)).isNull();
        assertThat(sec.mention(7.5)).isEqualTo("Avertissement travail");

        var sup = regles(TypeEtablissement.SUPERIEUR);
        assertThat(sup.mention(10.0)).isEqualTo("Passable");
        assertThat(sup.mention(13.0)).isEqualTo("Assez bien");
        assertThat(sup.mention(17.0)).isEqualTo("Très bien");
        assertThat(sup.mention(9.5)).isNull();

        var pri = regles(TypeEtablissement.PRIMAIRE);
        assertThat(pri.versEchelle(11.75)).isEqualTo(5.88);
        assertThat(pri.sur20(5.0)).isEqualTo(10.0);
        assertThat(pri.admis(5.0)).isTrue();
        assertThat(pri.admis(4.9)).isFalse();
        assertThat(pri.mention(8.0)).isEqualTo("Félicitations");
        assertThat(pri.versEchelle(null)).isNull();
    }
}
