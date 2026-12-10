package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Bulletin : moyennes ramenées sur 20, coefficients, rangs ex aequo, statistiques de classe et PDF. */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BulletinServiceTest {

    @Autowired BulletinService bulletinService;
    @Autowired DocumentPdfService pdfService;
    @Autowired CalendrierScolaire calendrier;
    @Autowired ClasseRepository classeRepository;
    @Autowired MatiereRepository matiereRepository;
    @Autowired MatiereClasseRepository matiereClasseRepository;
    @Autowired EleveRepository eleveRepository;
    @Autowired EnseignantRepository enseignantRepository;
    @Autowired EvaluationRepository evaluationRepository;
    @Autowired NoteEvaluationRepository noteRepository;
    @Autowired BaremeService baremeService;
    @Autowired UniteEnseignementRepository ueRepository;

    @Test
    void baremesLmdEtPrimaire() throws Exception {
        Classe l1 = classeRepository.save(Classe.builder().nom("L1 Info").build());
        UniteEnseignement ue1 = ueRepository.save(UniteEnseignement.builder().classe(l1).code("UE1").intitule("Informatique fondamentale").credits(6).build());
        UniteEnseignement ue2 = ueRepository.save(UniteEnseignement.builder().classe(l1).code("UE2").intitule("Langues").credits(3).build());
        Matiere algo = matiereRepository.save(Matiere.builder().nom("Algorithmique").build());
        Matiere archi = matiereRepository.save(Matiere.builder().nom("Architecture").build());
        Matiere anglais = matiereRepository.save(Matiere.builder().nom("Anglais").build());
        matiereClasseRepository.save(MatiereClasse.builder().matiere(algo).classe(l1).coefficient(2.0).ue(ue1).build());
        matiereClasseRepository.save(MatiereClasse.builder().matiere(archi).classe(l1).coefficient(1.0).ue(ue1).build());
        matiereClasseRepository.save(MatiereClasse.builder().matiere(anglais).classe(l1).coefficient(1.0).ue(ue2).build());
        Enseignant prof = enseignantRepository.save(Enseignant.builder().nom("Yao").prenom("Ines").email("ines@lmd.test")
                .motDePasse("x").role(UserRole.TEACHER).build());
        Eleve awa = eleve("Awa", l1), bema = eleve("Bema", l1);
        LocalDate date = calendrier.getPeriodes().get(0).debut().plusDays(5);
        Evaluation eAlgo = evaluation(algo, l1, prof, date), eArchi = evaluation(archi, l1, prof, date), eAng = evaluation(anglais, l1, prof, date);
        note(eAlgo, awa, prof, 14, 20); note(eArchi, awa, prof, 11, 20); note(eAng, awa, prof, 8, 20);
        note(eAlgo, bema, prof, 8, 20); note(eArchi, bema, prof, 6, 20); note(eAng, bema, prof, 12, 20);
        try {
            // Supérieur : UE et crédits, compensation, mentions Passable… Très bien, sans rang
            var lmd = BaremeService.recommande(mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.SUPERIEUR);
            baremeService.enregistrer(lmd);
            var bs = bulletinService.bulletinsClasse(l1.getId(), Trimestre.TRIMESTRE1);
            var a = bs.stream().filter(b -> b.prenom().equals("Awa")).findFirst().orElseThrow();
            var b = bs.stream().filter(x -> x.prenom().equals("Bema")).findFirst().orElseThrow();
            assertThat(a.lmd()).isTrue();
            assertThat(a.afficherRang()).isFalse();
            assertThat(a.ues()).extracting(BulletinService.LigneUE::moyenne).containsExactly(13.0, 8.0);
            assertThat(a.moyenne()).isEqualTo(11.33);                  // (13×6 + 8×3) / 9
            assertThat(a.ues().get(1).resultat()).isEqualTo("Compensée");
            assertThat(a.creditsAcquis()).isEqualTo(9);
            assertThat(a.mention()).isEqualTo("Passable");
            assertThat(a.resultatPeriode()).endsWith("validé").doesNotContain("non");
            assertThat(b.moyenne()).isEqualTo(8.89);                   // (7,33×6 + 12×3) / 9
            assertThat(b.ues()).extracting(BulletinService.LigneUE::resultat).containsExactly("Non acquise", "Acquise");
            assertThat(b.creditsAcquis()).isEqualTo(3);
            assertThat(b.mention()).isNull();
            String texte = texte(pdfService.bulletins(bs));
            java.nio.file.Files.write(java.nio.file.Path.of("target", "rendu", "releve-lmd.pdf"), pdfService.bulletins(bs));
            assertThat(texte).contains("RELEVÉ DE NOTES").contains("UE1 - Informatique fondamentale").contains("Crédits : 9 / 9").doesNotContain("Rang :");

            // Note éliminatoire : une UE sous 9 ne se compense plus
            lmd.setNoteEliminatoire(9.0);
            baremeService.enregistrer(lmd);
            var a2 = bulletinService.bulletin(awa.getId(), Trimestre.TRIMESTRE1);
            assertThat(a2.creditsAcquis()).isEqualTo(6);
            assertThat(a2.ues().get(1).resultat()).isEqualTo("Non acquise");

            // Primaire : notes sur 10, admission à 5, coefficients classiques
            baremeService.enregistrer(BaremeService.recommande(mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.PRIMAIRE));
            var p = bulletinService.bulletin(awa.getId(), Trimestre.TRIMESTRE1);
            assertThat(p.lmd()).isFalse();
            assertThat(p.echelle()).isEqualTo(10);
            assertThat(p.moyenne()).isEqualTo(5.88);                   // (14×2 + 11 + 8) / 4 = 11,75 sur 20
            assertThat(p.lignes().get(0).moyenne()).isEqualTo(7.0);    // 14 sur 20 → 7 sur 10
            assertThat(texte(pdfService.bulletins(List.of(p)))).contains("Moy./10").contains("/ 10");
            assertThat(bulletinService.moyennesAnnuelles(l1.getId()).get(awa.getId())).isEqualTo(5.88);
        } finally {
            baremeService.retablir();
        }
    }

    @Test
    void bulletinPondereEtPdf() throws Exception {
        Classe classe = classeRepository.save(Classe.builder().nom("3e B").build());
        Matiere maths = matiereRepository.save(Matiere.builder().nom("Mathématiques").build());
        Matiere francais = matiereRepository.save(Matiere.builder().nom("Français").build());
        matiereClasseRepository.save(MatiereClasse.builder().matiere(maths).classe(classe).coefficient(4.0).importance("PRINCIPALE").build());
        matiereClasseRepository.save(MatiereClasse.builder().matiere(francais).classe(classe).coefficient(2.0).build());
        Enseignant prof = enseignantRepository.save(Enseignant.builder().nom("Kouassi").prenom("Marc").email("marc@bulletin.test")
                .motDePasse("x").role(UserRole.TEACHER).build());
        Eleve awa = eleve("Awa", classe), bema = eleve("Bema", classe), cisse = eleve("Cissé", classe);

        LocalDate date = calendrier.getPeriodes().get(0).debut().plusDays(5);
        Evaluation evMaths = evaluation(maths, classe, prof, date);
        Evaluation evFr = evaluation(francais, classe, prof, date);
        note(evMaths, awa, prof, 16, 20);
        note(evMaths, bema, prof, 8, 20);
        note(evFr, awa, prof, 5, 10);   // 10 / 20
        note(evFr, bema, prof, 9, 10);  // 18 / 20
        note(evFr, cisse, prof, 7, 10); // 14 / 20, pas de note de maths

        var bulletins = bulletinService.bulletinsClasse(classe.getId(), Trimestre.TRIMESTRE1);
        var bA = bulletins.stream().filter(b -> b.prenom().equals("Awa")).findFirst().orElseThrow();
        var bB = bulletins.stream().filter(b -> b.prenom().equals("Bema")).findFirst().orElseThrow();
        var bC = bulletins.stream().filter(b -> b.prenom().equals("Cissé")).findFirst().orElseThrow();

        assertThat(bA.moyenne()).isEqualTo(14.0);   // (16×4 + 10×2) / 6
        assertThat(bB.moyenne()).isEqualTo(11.33);  // (8×4 + 18×2) / 6
        assertThat(bC.moyenne()).isEqualTo(14.0);   // seule matière notée
        assertThat(bA.rang()).isEqualTo(1);
        assertThat(bC.rang()).isEqualTo(1);          // ex aequo
        assertThat(bB.rang()).isEqualTo(3);
        assertThat(bA.effectif()).isEqualTo(3);
        assertThat(bA.moyenneClasse()).isEqualTo(13.11);
        assertThat(bA.mention()).isEqualTo("Encouragements");
        assertThat(bA.lignes().get(0).matiere()).isEqualTo("Mathématiques"); // matière principale en premier
        assertThat(bA.lignes().get(0).rang()).isEqualTo(1);
        assertThat(bA.lignes().get(0).enseignant()).isNull();                // aucun cours planifié
        assertThat(bA.totalCoefficients()).isEqualTo(6.0);

        byte[] pdf = pdfService.bulletins(bulletins);
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target", "rendu"));
        java.nio.file.Files.write(java.nio.file.Path.of("target", "rendu", "bulletins.pdf"), pdf); // pour relecture
        String texte = texte(pdf);
        assertThat(texte).contains("BULLETIN DE NOTES", "Mathématiques", "14,00", "Encouragements", "TEST Awa");

        byte[] cert = pdfService.certificat(new DocumentPdfService.Certificat("Test", "Awa", "F", LocalDate.of(2013, 4, 2),
                "Abidjan", "12345678A", "3e B"));
        java.nio.file.Files.write(java.nio.file.Path.of("target", "rendu", "certificat.pdf"), cert);
        String certificat = texte(cert);
        assertThat(certificat).contains("CERTIFICAT DE SCOLARITÉ", "TEST Awa", "née le 02/04/2013 à Abidjan", "3e B");
    }

    private static String texte(byte[] pdf) throws Exception {
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private Eleve eleve(String prenom, Classe classe) {
        return eleveRepository.save(Eleve.builder().nom("Test").prenom(prenom).email(prenom.toLowerCase().replace("é", "e") + "@bulletin.test")
                .motDePasse("x").role(UserRole.STUDENT).nationalite("CI").classe(classe).build());
    }

    private Evaluation evaluation(Matiere m, Classe c, Enseignant e, LocalDate date) {
        return evaluationRepository.save(Evaluation.builder().typeNote("Devoir").dateEvaluation(date).dureeMinutes(60)
                .dateAnnonce(LocalDateTime.now()).statut(Evaluation.StatutEvaluation.TERMINEE).enseignant(e).classe(c).matiere(m).build());
    }

    private void note(Evaluation ev, Eleve eleve, Enseignant e, double valeur, double max) {
        noteRepository.save(NoteEvaluation.builder().evaluation(ev).eleve(eleve).enseignant(e)
                .noteObtenue(BigDecimal.valueOf(valeur)).noteMax(BigDecimal.valueOf(max)).statut(NoteEvaluation.StatutNote.NOTEE).build());
    }
}
