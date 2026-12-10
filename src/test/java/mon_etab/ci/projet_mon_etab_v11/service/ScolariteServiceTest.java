package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeFrais;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScolariteServiceTest {

    private final LocalDate auj = LocalDate.now();
    private final Classe sixieme = classe(1L), cinquieme = classe(2L);

    private static Classe classe(Long id) {
        Classe c = new Classe();
        c.setId(id);
        c.setNom("C" + id);
        return c;
    }

    private Eleve eleve(Classe c) {
        Eleve e = new Eleve();
        e.setId(7L);
        e.setPrenom("Awa");
        e.setNom("Koné");
        e.setClasse(c);
        return e;
    }

    private Frais frais(long id, TypeFrais type, Classe classe, boolean obligatoire, Object... tranches) {
        Frais f = Frais.builder().id(id).libelle(type.getLibelle()).type(type).classe(classe).obligatoire(obligatoire).build();
        long total = 0;
        for (int i = 0; i < tranches.length; i += 2) {
            long m = (Long) tranches[i];
            total += m;
            f.getEcheances().add(EcheanceFrais.builder().frais(f).ordre(i / 2 + 1).libelle("T" + (i / 2 + 1)).montant(m).dateLimite((LocalDate) tranches[i + 1]).build());
        }
        f.setMontant(total);
        return f;
    }

    private Paiement paiement(long montant, Frais f, boolean annule) {
        return Paiement.builder().montant(montant).frais(f).annule(annule).mode(ModePaiement.ESPECES).datePaiement(LocalDateTime.now()).build();
    }

    @Test
    void paiementsImputesSurLesEcheancesLesPlusAnciennes() {
        Frais scol = frais(1, TypeFrais.SCOLARITE, null, true, 50_000L, auj.minusDays(40), 50_000L, auj.minusDays(5), 50_000L, auj.plusDays(60));
        var s = ScolariteService.calculer(eleve(sixieme), List.of(scol), List.of(),
                List.of(paiement(70_000, null, false), paiement(30_000, null, true)));

        assertThat(s.du()).isEqualTo(150_000);
        assertThat(s.paye()).isEqualTo(70_000);
        assertThat(s.reste()).isEqualTo(80_000);
        assertThat(s.enRetard()).isEqualTo(30_000); // 2e tranche partiellement payée, échue
        assertThat(s.echeances()).extracting(ScolariteService.Echeance::statut).containsExactly("Payée", "En retard", "À venir");
        assertThat(s.prochaine().tranche()).isEqualTo("T2");
    }

    @Test
    void classeRemiseAbonnementEtFraisVise() {
        Frais scol = frais(1, TypeFrais.SCOLARITE, null, true, 60_000L, auj.minusDays(10), 60_000L, auj.plusDays(30));
        Frais autreClasse = frais(2, TypeFrais.EXAMEN, cinquieme, true, 10_000L, auj.minusDays(1));
        Frais cantine = frais(3, TypeFrais.CANTINE, null, false, 20_000L, auj.plusDays(10));
        Frais transport = frais(4, TypeFrais.TRANSPORT, null, false, 15_000L, auj.minusDays(3));
        Eleve e = eleve(sixieme);
        var bourse = AjustementFrais.builder().eleve(e).frais(scol).remise(70_000).build();
        var abonnement = AjustementFrais.builder().eleve(e).frais(cantine).souscrit(true).build();

        var s = ScolariteService.calculer(e, List.of(scol, autreClasse, cantine, transport), List.of(bourse, abonnement),
                List.of(paiement(25_000, cantine, false)));

        // Scolarité 120 000 − 70 000 de bourse (sur la dernière tranche puis l'avant-dernière) + cantine 20 000 ; ni examen de 5e ni transport
        assertThat(s.echeances()).extracting(ScolariteService.Echeance::du).containsExactly(50_000L, 20_000L);
        assertThat(s.du()).isEqualTo(70_000);
        // 20 000 sur la cantine, le surplus de 5 000 sur l'échéance la plus ancienne
        assertThat(s.echeances().get(1).reste()).isZero();
        assertThat(s.echeances().get(0).paye()).isEqualTo(5_000);
        assertThat(s.enRetard()).isEqualTo(45_000);
        assertThat(s.avance()).isZero();
    }

    @Test
    void tropPercuEtEleveSansClasse() {
        Frais scol = frais(1, TypeFrais.SCOLARITE, null, true, 10_000L, auj.plusDays(5));
        var s = ScolariteService.calculer(eleve(sixieme), List.of(scol), List.of(), List.of(paiement(12_500, null, false)));
        assertThat(s.reste()).isZero();
        assertThat(s.avance()).isEqualTo(2_500);
        assertThat(s.aJour()).isTrue();

        var sansClasse = ScolariteService.calculer(eleve(null), List.of(scol), List.of(), List.of());
        assertThat(sansClasse.du()).isZero();
    }

    @Test
    void montantsFormates() {
        assertThat(Montants.nombre(125_000)).isEqualTo("125 000");
        assertThat(Montants.nombre(1_250_500)).isEqualTo("1 250 500");
        assertThat(Montants.nombre(500)).isEqualTo("500");
    }
}
