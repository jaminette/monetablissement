package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.entity.Incident;
import mon_etab.ci.projet_mon_etab_v11.enums.Distinction;
import mon_etab.ci.projet_mon_etab_v11.enums.Sanction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConseilEtSmsTest {

    private static final BaremeService.Regles SECONDAIRE = regles(mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.SECONDAIRE);

    static BaremeService.Regles regles(mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement t) {
        var b = BaremeService.recommande(t);
        return new BaremeService.Regles(b.getSysteme(), b.getStyleMention(), b.getEchelle(), b.getSeuilAdmission(), b.getSeuilMention1(),
                b.getSeuilMention2(), b.getSeuilMention3(), b.getSeuilAvertissement(), b.isAfficherRang(), b.isCompensation(), b.getNoteEliminatoire());
    }

    private static Incident sanction(Sanction s) {
        return Incident.builder().sanction(s).build();
    }

    @Test
    void distinctionProposeeSelonMoyenneEtConduite() {
        assertThat(ConseilClasseService.proposer(17.0, List.of(), SECONDAIRE)).isEqualTo(Distinction.FELICITATIONS);
        assertThat(ConseilClasseService.proposer(14.5, List.of(), SECONDAIRE)).isEqualTo(Distinction.ENCOURAGEMENTS);
        assertThat(ConseilClasseService.proposer(12.0, List.of(), SECONDAIRE)).isEqualTo(Distinction.TABLEAU_HONNEUR);
        assertThat(ConseilClasseService.proposer(10.0, List.of(), SECONDAIRE)).isEqualTo(Distinction.AUCUNE);
        assertThat(ConseilClasseService.proposer(7.0, List.of(), SECONDAIRE)).isEqualTo(Distinction.AVERTISSEMENT_TRAVAIL);
        assertThat(ConseilClasseService.proposer(5.0, List.of(), SECONDAIRE)).isEqualTo(Distinction.BLAME_TRAVAIL);
        assertThat(ConseilClasseService.proposer(null, List.of(), SECONDAIRE)).isEqualTo(Distinction.AUCUNE);
        // La conduite prime sur les résultats
        assertThat(ConseilClasseService.proposer(17.0, List.of(sanction(Sanction.AVERTISSEMENT)), SECONDAIRE)).isEqualTo(Distinction.AVERTISSEMENT_CONDUITE);
        assertThat(ConseilClasseService.proposer(15.0, List.of(sanction(Sanction.EXCLUSION_TEMPORAIRE)), SECONDAIRE)).isEqualTo(Distinction.BLAME_CONDUITE);
        // Un rappel à l'ordre ou un incident non traité ne change rien
        assertThat(ConseilClasseService.proposer(16.0, List.of(sanction(Sanction.RAPPEL), sanction(null)), SECONDAIRE)).isEqualTo(Distinction.FELICITATIONS);
    }

    @Test
    void numerosNormalisesAuFormatInternational() {
        SmsService sms = new SmsService("", "", "MonEtab", "225");
        assertThat(sms.normaliser("07 08 09 10 11")).isEqualTo("+2250708091011");
        assertThat(sms.normaliser("+225 05 44 33 22 11")).isEqualTo("+2250544332211");
        assertThat(sms.normaliser("00225 01 02 03 04 05")).isEqualTo("+2250102030405");
        assertThat(sms.normaliser("123")).isNull();
        assertThat(sms.normaliser(null)).isNull();
        assertThat(sms.disponible()).isFalse();
        assertThat(sms.envoyer("0708091011", "Test")).isFalse(); // sans passerelle : journal seulement
    }
}
