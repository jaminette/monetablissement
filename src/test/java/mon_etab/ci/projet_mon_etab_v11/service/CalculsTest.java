package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.HeureVacation;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutVacation;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Calculs sensibles, sans base de données : rangs, arrondis, barèmes, mentions, vacations, montants, outils de sécurité. */
class CalculsTest {

    @Test
    void rangsAvecExAequoEtNonClasses() {
        Map<Long, Double> m = new HashMap<>();
        m.put(1L, 15.0);
        m.put(2L, 15.0);
        m.put(3L, 12.0);
        m.put(4L, null);
        m.put(5L, 9.5);
        var r = BulletinService.rangs(m);
        assertThat(r).containsEntry(1L, 1).containsEntry(2L, 1).containsEntry(3L, 3).containsEntry(5L, 4).doesNotContainKey(4L);
    }

    @Test
    void arrondiAuCentieme() {
        assertThat(BulletinService.arrondi(11.3333)).isEqualTo(11.33);
        assertThat(BulletinService.arrondi(9.996)).isEqualTo(10.0);
        assertThat(BulletinService.arrondi(14.0)).isEqualTo(14.0);
    }

    private static BaremeService.Regles regles(TypeEtablissement type) {
        var b = BaremeService.recommande(type);
        return new BaremeService.Regles(b.getSysteme(), b.getStyleMention(), b.getEchelle(), b.getSeuilAdmission(), b.getSeuilMention1(),
                b.getSeuilMention2(), b.getSeuilMention3(), b.getSeuilAvertissement(), b.isAfficherRang(), b.isCompensation(), b.getNoteEliminatoire());
    }

    @Test
    void baremePrimaireSurDix() {
        var r = regles(TypeEtablissement.PRIMAIRE);
        assertThat(r.echelle()).isEqualTo(10);
        assertThat(r.versEchelle(15.0)).isEqualTo(7.5);
        assertThat(r.versEchelle(13.33)).isEqualTo(6.67);
        assertThat(r.sur20(7.5)).isEqualTo(15.0);
        assertThat(r.admis(5.0)).isTrue();
        assertThat(r.admis(4.99)).isFalse();
        assertThat(r.mention(8.0)).isEqualTo("Félicitations");
        assertThat(r.mention(3.9)).isEqualTo("Avertissement travail");
        assertThat(r.mention(5.5)).isNull();
    }

    @Test
    void mentionsDuSecondaire() {
        var r = regles(TypeEtablissement.SECONDAIRE);
        assertThat(r.echelle()).isEqualTo(20);
        assertThat(r.mention(16.0)).isEqualTo("Félicitations");
        assertThat(r.mention(15.99)).isEqualTo("Encouragements");
        assertThat(r.mention(12.0)).isEqualTo("Tableau d'honneur");
        assertThat(r.mention(10.0)).isNull();
        assertThat(r.mention(7.99)).isEqualTo("Avertissement travail");
        assertThat(r.mention(null)).isNull();
        assertThat(r.admis(10.0)).isTrue();
    }

    @Test
    void montantsDesVacations() {
        Enseignant e = Enseignant.builder().nom("Bamba").prenom("Issa").tauxHoraire(5555L).vacataire(true).build();
        var aValider = HeureVacation.builder().enseignant(e).date(LocalDate.now()).minutes(90).statut(StatutVacation.A_VALIDER).build();
        var validee = HeureVacation.builder().enseignant(e).date(LocalDate.now()).minutes(60).statut(StatutVacation.VALIDEE).montant(6000L).build();
        var payee = HeureVacation.builder().enseignant(e).date(LocalDate.now()).minutes(60).statut(StatutVacation.PAYEE).montant(4000L).build();
        var etat = VacationService.etat(e, List.of(aValider, validee, payee));
        assertThat(etat.montantAValider()).isEqualTo(8333); // 1 h 30 × 5 555 = 8 332,5 arrondi
        assertThat(etat.montantValide()).isEqualTo(6000);   // montant figé à la validation, pas recalculé
        assertThat(etat.montantPaye()).isEqualTo(4000);
        assertThat(etat.heures()).isEqualTo(3.5);
        assertThat(etat.total()).isEqualTo(18_333);
        assertThat(aValider.montantAuTaux(5555)).isEqualTo(8333);
        assertThat(validee.montantAuTaux(9999)).isEqualTo(6000);
    }

    @Test
    void separateurDeMilliers() {
        assertThat(Montants.nombre(1_234_567)).isEqualTo("1 234 567");
        assertThat(Montants.nombre(125_000)).isEqualTo("125 000");
        assertThat(Montants.nombre(999)).isEqualTo("999");
        assertThat(Montants.nombre(0)).isEqualTo("0");
    }

    @Test
    void outilsDeSecurite() {
        assertThat(DoubleAuthService.masquer("admin@gmail.com")).isEqualTo("ad•••@gmail.com");
        assertThat(DoubleAuthService.masquer("a@b.ci")).isEqualTo("a•••@b.ci");
        String e1 = MotDePasseOublieService.empreinte("jeton-1");
        assertThat(e1).hasSize(64).isEqualTo(MotDePasseOublieService.empreinte("jeton-1")).isNotEqualTo(MotDePasseOublieService.empreinte("jeton-2"));
        var c = SauvegardeService.cible("jdbc:postgresql://db.local:5433/ecole?ssl=true");
        assertThat(c.hote()).isEqualTo("db.local");
        assertThat(c.port()).isEqualTo("5433");
        assertThat(c.base()).isEqualTo("ecole");
        assertThat(SauvegardeService.cible("jdbc:postgresql://localhost/monetab").port()).isEqualTo("5432");
        assertThat(SauvegardeService.cible("jdbc:h2:mem:test")).isNull();
        assertThat(SauvegardeService.NOM.matcher("monetab-20261210-023000.dump").matches()).isTrue();
        assertThat(SauvegardeService.NOM.matcher("../monetab-20261210-023000.dump").matches()).isFalse();
    }
}
