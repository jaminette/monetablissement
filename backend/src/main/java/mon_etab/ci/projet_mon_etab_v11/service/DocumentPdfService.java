package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import java.util.Locale;

/** Documents officiels au format PDF (A4) : bulletins de notes et certificats de scolarité. */
@Service
@Slf4j
@RequiredArgsConstructor
public class DocumentPdfService {

    private final CarteScolaireService carteService;
    private final PhotoService photoService;
    private final Montants montants;
    private final BaremeService baremeService;

    public record Certificat(String nom, String prenom, String sexe, LocalDate dateNaissance, String lieuNaissance,
                             String matricule, String classe) {}

    private static final PDFont NORMAL = PDType1Font.HELVETICA;
    private static final PDFont GRAS = PDType1Font.HELVETICA_BOLD;
    private static final PDFont ITALIQUE = PDType1Font.HELVETICA_OBLIQUE;
    private static final Color ENCRE = new Color(0x11, 0x18, 0x27);
    private static final Color GRIS = new Color(0x4B, 0x55, 0x63);
    private static final Color TRAIT = new Color(0xD1, 0xD5, 0xDB);
    private static final Color FOND = new Color(0xF3, 0xF4, 0xF6);
    private static final Color BLEU = new Color(0x12, 0x20, 0x5E);
    private static final Color ROUGE = new Color(0x9A, 0x2F, 0x08);
    private static final DateTimeFormatter JJ_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float L = PDRectangle.A4.getWidth(), H = PDRectangle.A4.getHeight(), M = 36;

    // ── Bulletins ────────────────────────────────────────────────────────────────────────────

    public byte[] bulletins(List<BulletinService.Bulletin> bulletins) {
        var entete = carteService.entete();
        try (PDDocument doc = new PDDocument()) {
            for (var b : bulletins) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (Page p = new Page(doc, page)) {
                    float y = enTete(p, entete);
                    y = bandeau(p, y, (b.lmd() ? "RELEVÉ DE NOTES - " : "BULLETIN DE NOTES - ") + b.libellePeriode().toUpperCase(Locale.FRENCH), "Année scolaire " + b.annee());
                    y = identite(p, doc, y, b);
                    y = tableauNotes(p, y, b);
                    y = resultats(p, y, b);
                    signatures(p, y, entete, "Le parent ou tuteur");
                    pied(p, "Bulletin édité le " + LocalDate.now().format(JJ_MM_AAAA) + " - " + b.prenom() + " " + b.nom() + " - " + b.classe());
                }
            }
            return enregistrer(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private float identite(Page p, PDDocument doc, float y, BulletinService.Bulletin b) throws IOException {
        float h = 74, x = M;
        p.cadre(x, y - h, L - 2 * M, h, TRAIT, null);
        float photoL = 52, photoH = 64;
        boolean photo = image(p, doc, b.photoPath(), L - M - photoL - 6, y - 5 - photoH, photoL, photoH);
        if (!photo) {
            p.cadre(L - M - photoL - 6, y - 5 - photoH, photoL, photoH, TRAIT, FOND);
            p.texteCentre(L - M - photoL / 2 - 6, y - 40, GRAS, 14, GRIS, initiales(b.prenom(), b.nom()));
        }
        float c1 = x + 10, c2 = x + 250, ly = y - 16;
        champ(p, c1, ly, "Nom et prénoms", (b.nom() == null ? "" : b.nom().toUpperCase(Locale.FRENCH)) + " " + nn(b.prenom()), true);
        champ(p, c2, ly, "Matricule", nn(b.matricule()), true);
        ly -= 18;
        champ(p, c1, ly, "Né(e) le", (b.dateNaissance() != null ? b.dateNaissance().format(JJ_MM_AAAA) : "-")
                + (b.lieuNaissance() != null && !b.lieuNaissance().isBlank() ? " à " + b.lieuNaissance() : ""), false);
        champ(p, c2, ly, "Sexe", nn(b.sexe()), false);
        ly -= 18;
        champ(p, c1, ly, "Classe", b.classe() + "   (effectif : " + b.effectif() + ")", true);
        champ(p, c2, ly, "Redoublant(e)", b.redoublant() ? "Oui" : "Non", false);
        return y - h - 12;
    }

    private float tableauNotes(Page p, float y, BulletinService.Bulletin b) throws IOException {
        double seuil = baremeService.regles().seuilAdmission();
        boolean rangs = b.afficherRang();
        // Sans rang, la colonne revient aux appréciations
        float[] w = rangs ? new float[]{158, 46, 34, 52, 38, 50, 145} : new float[]{158, 46, 34, 52, 0, 50, 183};
        String[] titres = {"Matières", "Moy./" + b.echelle(), "Coef.", "Moy. x coef.", "Rang", "Moy. classe", "Appréciations"};
        float x0 = M, hTete = 20;
        p.cadre(x0, y - hTete, L - 2 * M, hTete, TRAIT, BLEU);
        float x = x0;
        for (int i = 0; i < w.length; i++) {
            if (w[i] == 0) continue;
            if (i == 0 || i == w.length - 1) {
                p.texte(x + 6, y - 13.5f, GRAS, 8, Color.WHITE, titres[i]);
            } else {
                p.texteCentre(x + w[i] / 2, y - 13.5f, GRAS, 8, Color.WHITE, titres[i]);
            }
            x += w[i];
        }
        y -= hTete;
        Map<String, BulletinService.LigneUE> ues = new HashMap<>();
        b.ues().forEach(u -> ues.put(u.code(), u));
        int nbLignes = b.lignes().size() + (b.lmd() ? ues.size() : 0);
        float hLigne = nbLignes > 18 ? 16 : nbLignes > 14 ? 19 : 23;
        int i = 0;
        String ueCourante = null;
        for (var l : b.lignes()) {
            if (b.lmd() && !Objects.equals(l.ue(), ueCourante) && ues.containsKey(l.ue())) {
                ueCourante = l.ue();
                var u = ues.get(ueCourante);
                float hu = Math.min(hLigne, 18);
                p.cadre(x0, y - hu, L - 2 * M, hu, TRAIT, new Color(0xEE, 0xF1, 0xFD));
                float bu = y - hu / 2 - 3;
                String titre = u.code().equals(l.matiere()) ? u.intitule() : u.code() + " - " + u.intitule();
                p.texte(x0 + 6, bu, GRAS, 8, BLEU, couper(titre, GRAS, 8, w[0] - 10).get(0));
                p.texteCentre(x0 + w[0] + w[1] / 2, bu, GRAS, 9, u.moyenne() != null && u.moyenne() < seuil ? ROUGE : BLEU, note(u.moyenne()));
                p.texteCentre(x0 + w[0] + w[1] + w[2] / 2, bu, GRAS, 8, BLEU, u.credits() + " cr.");
                boolean ok = "Acquise".equals(u.resultat()) || "Compensée".equals(u.resultat());
                p.texte(x0 + w[0] + w[1] + w[2] + w[3] + w[4] + w[5] + 6, bu, GRAS, 8, ok ? new Color(0x0B, 0x7A, 0x5C) : ROUGE, "UE " + u.resultat().toLowerCase(Locale.FRENCH));
                y -= hu;
                if (u.code().equals(l.matiere())) {
                    continue; // matière sans UE : la ligne d'unité suffit
                }
            }
            p.cadre(x0, y - hLigne, L - 2 * M, hLigne, TRAIT, i++ % 2 == 1 ? new Color(0xFA, 0xFA, 0xFB) : null);
            float base = y - hLigne / 2 - 3;
            x = x0;
            float retrait = b.lmd() ? 10 : 6;
            if (l.enseignant() != null && hLigne >= 22) {
                p.texte(x + retrait, base + 4, GRAS, 8.5f, ENCRE, l.matiere());
                p.texte(x + retrait, base - 5, NORMAL, 6.5f, GRIS, l.enseignant());
            } else {
                p.texte(x + retrait, base, GRAS, 8.5f, ENCRE, l.matiere());
            }
            x += w[0];
            p.texteCentre(x + w[1] / 2, base, GRAS, 9, l.moyenne() != null && l.moyenne() < seuil ? ROUGE : ENCRE, note(l.moyenne()));
            x += w[1];
            p.texteCentre(x + w[2] / 2, base, NORMAL, 8.5f, ENCRE, coef(l.coefficient()));
            x += w[2];
            p.texteCentre(x + w[3] / 2, base, NORMAL, 8.5f, ENCRE, note(l.points()));
            x += w[3];
            if (rangs) {
                p.texteCentre(x + w[4] / 2, base, NORMAL, 8.5f, ENCRE, rang(l.rang()));
            }
            x += w[4];
            p.texteCentre(x + w[5] / 2, base, NORMAL, 8.5f, GRIS, note(l.moyenneClasse()));
            x += w[5];
            p.texte(x + 6, base, ITALIQUE, 8, ENCRE, l.appreciation());
            y -= hLigne;
        }
        // Totaux
        p.cadre(x0, y - 20, L - 2 * M, 20, TRAIT, FOND);
        float base = y - 13.5f;
        p.texte(x0 + 6, base, GRAS, 8.5f, ENCRE, b.lmd() ? "TOTAL DES CRÉDITS" : "TOTAUX");
        x = x0 + w[0] + w[1];
        p.texteCentre(x + w[2] / 2, base, GRAS, 8.5f, ENCRE, b.lmd() ? String.valueOf(b.creditsTotal()) : coef(b.totalCoefficients()));
        x += w[2];
        p.texteCentre(x + w[3] / 2, base, GRAS, 8.5f, ENCRE, note(b.totalPoints()));
        return y - 20 - 12;
    }

    private float resultats(Page p, float y, BulletinService.Bulletin b) throws IOException {
        float l3 = (L - 2 * M - 16) / 3, h = 70;
        // Moyenne et rang
        p.cadre(M, y - h, l3, h, BLEU, new Color(0xEE, 0xF1, 0xFD));
        p.texte(M + 10, y - 15, GRAS, 7.5f, BLEU, "MOYENNE GÉNÉRALE");
        double seuil = baremeService.regles().seuilAdmission();
        p.texte(M + 10, y - 42, GRAS, 22, b.moyenne() != null && b.moyenne() < seuil ? ROUGE : BLEU, note(b.moyenne()));
        p.texte(M + 10 + GRAS.getStringWidth(propre(note(b.moyenne()))) / 1000 * 22 + 4, y - 42, NORMAL, 10, GRIS, "/ " + b.echelle());
        if (b.lmd()) {
            p.texte(M + 10, y - 60, GRAS, 9, ENCRE, "Crédits : " + (b.creditsAcquis() != null ? b.creditsAcquis() + " / " + b.creditsTotal() : "-")
                    + (b.resultatPeriode() != null ? "  -  " + b.resultatPeriode() : ""));
        } else if (b.afficherRang()) {
            p.texte(M + 10, y - 60, GRAS, 9, ENCRE, "Rang : " + (b.rang() != null ? rang(b.rang()) + " sur " + b.effectif() : "-"));
        }
        // Classe
        float x = M + l3 + 8;
        p.cadre(x, y - h, l3, h, TRAIT, null);
        p.texte(x + 10, y - 15, GRAS, 7.5f, GRIS, "RÉSULTATS DE LA CLASSE");
        ligne(p, x + 10, x + l3 - 10, y - 32, "Moyenne de la classe", note(b.moyenneClasse()));
        ligne(p, x + 10, x + l3 - 10, y - 46, "Plus forte moyenne", note(b.maxClasse()));
        ligne(p, x + 10, x + l3 - 10, y - 60, "Plus faible moyenne", note(b.minClasse()));
        // Assiduité
        x += l3 + 8;
        p.cadre(x, y - h, l3, h, TRAIT, null);
        p.texte(x + 10, y - 15, GRAS, 7.5f, GRIS, "ASSIDUITÉ");
        ligne(p, x + 10, x + l3 - 10, y - 32, "Absences justifiées", String.valueOf(b.absencesJustifiees()));
        ligne(p, x + 10, x + l3 - 10, y - 46, "Absences non justifiées", String.valueOf(b.absencesNonJustifiees()));
        ligne(p, x + 10, x + l3 - 10, y - 60, "Retards", String.valueOf(b.retards()));
        y -= h + 10;

        // Appréciation, mention, récapitulatif
        float h2 = b.derniere() ? 76 : 62;
        p.cadre(M, y - h2, L - 2 * M, h2, TRAIT, null);
        p.texte(M + 10, y - 15, GRAS, 7.5f, GRIS, b.lmd() ? "APPRÉCIATION ET MENTION" : "APPRÉCIATION DU CONSEIL DE CLASSE");
        if (b.mention() != null) {
            float wm = GRAS.getStringWidth(propre(b.mention())) / 1000 * 8.5f + 16;
            boolean avert = b.mention().startsWith("Avertissement");
            p.cadre(L - M - 10 - wm, y - 21, wm, 15, avert ? ROUGE : new Color(0x0B, 0x7A, 0x5C), avert ? new Color(0xFD, 0xEC, 0xE6) : new Color(0xE3, 0xF4, 0xEC));
            p.texteCentre(L - M - 10 - wm / 2, y - 16.5f, GRAS, 8.5f, avert ? ROUGE : new Color(0x0B, 0x5C, 0x45), b.mention());
        }
        p.texte(M + 10, y - 32, ITALIQUE, 10, ENCRE, b.appreciation());
        StringBuilder recap = new StringBuilder();
        b.moyennesPeriodes().forEach((k, v) -> recap.append(recap.isEmpty() ? "" : "     ").append(k).append(" : ").append(note(v)));
        p.texte(M + 10, y - 50, NORMAL, 8.5f, GRIS, recap.toString());
        if (b.derniere()) {
            p.texte(M + 10, y - 66, GRAS, 9, ENCRE, "Moyenne annuelle : " + note(b.moyenneAnnuelle())
                    + (b.afficherRang() ? "     Rang : " + (b.rangAnnuel() != null ? rang(b.rangAnnuel()) + " sur " + b.effectif() : "-") : "")
                    + "     Décision : " + (b.decision() != null ? b.decision() : "en attente du conseil de classe"));
        }
        return y - h2 - 14;
    }

    // ── Certificat de scolarité ──────────────────────────────────────────────────────────────

    public byte[] certificat(Certificat c) {
        var entete = carteService.entete();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            try (Page p = new Page(doc, page)) {
                float y = enTete(p, entete) - 40;
                p.texteCentre(L / 2, y, GRAS, 20, BLEU, "CERTIFICAT DE SCOLARITÉ");
                p.trait(L / 2 - 90, y - 8, L / 2 + 90, y - 8, BLEU);
                y -= 60;
                boolean fille = c.sexe() != null && c.sexe().trim().toUpperCase(Locale.ROOT).startsWith("F");
                String e = fille ? "e" : "";
                List<String> paragraphes = List.of(
                        "Je soussigné(e), le Chef d'établissement de " + entete.etablissement()
                                + (entete.ville() != null && !entete.ville().isBlank() ? " (" + entete.ville() + ")" : "") + ", certifie que :",
                        "",
                        (fille ? "L'élève " : "L'élève ") + (c.nom() == null ? "" : c.nom().toUpperCase(Locale.FRENCH)) + " " + nn(c.prenom()) + ",",
                        "né" + e + " le " + (c.dateNaissance() != null ? c.dateNaissance().format(JJ_MM_AAAA) : "......................")
                                + " à " + (c.lieuNaissance() != null && !c.lieuNaissance().isBlank() ? c.lieuNaissance() : "......................") + ",",
                        "matricule " + nn(c.matricule()) + ",",
                        "",
                        "est régulièrement inscrit" + e + " dans notre établissement en classe de " + nn(c.classe())
                                + " pour l'année scolaire " + entete.anneeScolaire() + ".",
                        "",
                        "En foi de quoi, le présent certificat lui est délivré pour servir et valoir ce que de droit.");
                for (String par : paragraphes) {
                    if (par.isEmpty()) {
                        y -= 10;
                        continue;
                    }
                    for (String ligne : couper(par, NORMAL, 12, L - 2 * M - 40)) {
                        p.texte(M + 20, y, ligne.startsWith("L'élève") ? GRAS : NORMAL, 12, ENCRE, ligne);
                        y -= 20;
                    }
                }
                signatures(p, y - 30, entete, null);
                pied(p, "Certificat édité le " + LocalDate.now().format(JJ_MM_AAAA) + " - valable pour l'année scolaire " + entete.anneeScolaire());
            }
            return enregistrer(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ── Reçu de paiement ─────────────────────────────────────────────────────────────────────

    public byte[] recu(mon_etab.ci.projet_mon_etab_v11.entity.Paiement pay, ScolariteService.Situation sit) {
        var entete = carteService.entete();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            try (Page p = new Page(doc, page)) {
                float y = enTete(p, entete);
                y = bandeau(p, y, "REÇU DE PAIEMENT N° " + pay.getNumero(), "Année scolaire " + pay.getAnnee().getLibelle());
                if (pay.isAnnule()) {
                    p.cadre(M, y - 24, L - 2 * M, 24, ROUGE, new Color(0xFD, 0xEC, 0xE6));
                    p.texte(M + 10, y - 16, GRAS, 10, ROUGE, "PAIEMENT ANNULÉ le " + pay.getAnnuleLe().toLocalDate().format(JJ_MM_AAAA)
                            + " - " + nn(pay.getMotifAnnulation()));
                    y -= 34;
                }
                float h = 150;
                p.cadre(M, y - h, L - 2 * M, h, TRAIT, null);
                float c1 = M + 14, ly = y - 22;
                String[][] lignes = {
                        {"Reçu de", nn(pay.getPayeur())},
                        {"Pour l'élève", (sit.nom() == null ? "" : sit.nom().toUpperCase(Locale.FRENCH)) + " " + nn(sit.prenom())
                                + (sit.classe() != null ? "  -  " + sit.classe() : "")},
                        {"Objet", pay.getFrais() != null ? pay.getFrais().getLibelle() : "Frais de scolarité"},
                        {"Mode de paiement", pay.getMode().getLibelle() + (pay.getReference() != null ? "  (réf. " + pay.getReference() + ")" : "")},
                        {"Date", pay.getDatePaiement().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm"))},
                        {"Encaissé par", nn(pay.getEncaissePar())}};
                for (String[] l : lignes) {
                    p.texte(c1, ly, NORMAL, 8, GRIS, l[0].toUpperCase(Locale.FRENCH));
                    p.texte(c1 + 110, ly, GRAS, 10, ENCRE, l[1]);
                    ly -= 20;
                }
                // Montant
                float bw = 170, bx = L - M - bw - 14;
                p.cadre(bx, y - 70, bw, 52, BLEU, new Color(0xEE, 0xF1, 0xFD));
                p.texte(bx + 12, y - 34, GRAS, 7.5f, BLEU, "MONTANT REÇU");
                p.texte(bx + 12, y - 58, GRAS, 18, BLEU, montants.f(pay.getMontant()));
                y -= h + 14;

                // Situation après paiement
                p.texte(M, y, GRAS, 10, ENCRE, "Situation du compte au " + LocalDate.now().format(JJ_MM_AAAA));
                y -= 8;
                y = tableauEcheances(p, y - 4, sit);
                float l3 = (L - 2 * M - 16) / 3;
                String[][] tot = {{"TOTAL DÛ", montants.f(sit.du())}, {"TOTAL RÉGLÉ", montants.f(sit.paye())}, {"RESTE À PAYER", montants.f(sit.reste())}};
                for (int i = 0; i < 3; i++) {
                    float x = M + i * (l3 + 8);
                    p.cadre(x, y - 42, l3, 42, i == 2 && sit.reste() > 0 ? ROUGE : TRAIT, i == 2 ? FOND : null);
                    p.texte(x + 10, y - 15, GRAS, 7.5f, GRIS, tot[i][0]);
                    p.texte(x + 10, y - 33, GRAS, 13, i == 2 && sit.enRetard() > 0 ? ROUGE : ENCRE, tot[i][1]);
                }
                y -= 60;
                if (sit.avance() > 0) {
                    p.texte(M, y, NORMAL, 9, GRIS, "Avance à valoir sur les prochains frais : " + montants.f(sit.avance()));
                    y -= 16;
                }
                signatures(p, y - 10, entete, null);
                pied(p, "Reçu " + pay.getNumero() + " - à conserver. Toute réclamation doit être accompagnée de ce reçu.");
            }
            return enregistrer(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ── Facture et reçu de la plateforme (abonnement d'un établissement) ───────────────────────

    /** Émetteur des factures de la plateforme (nom et lignes de coordonnées). */
    public record Emetteur(String nom, List<String> lignes) {}

    /** Client d'une facture de la plateforme. */
    public record Client(String nom, String ville, String pays, String email, String telephone) {}

    /**
     * Facture d'abonnement (paiement null) ou reçu d'un de ses paiements. Montants en FCFA.
     */
    public byte[] facturePlateforme(Emetteur em, Client cl, FacturationService.FactureVue f, FacturationService.PaiementVue paiement) {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            try (Page p = new Page(doc, page)) {
                float y = H - M;
                // Émetteur
                p.texte(M, y - 14, GRAS, 18, BLEU, em.nom().toUpperCase(Locale.FRENCH));
                float ly = y - 30;
                for (String l : em.lignes()) {
                    p.texte(M, ly, NORMAL, 8, GRIS, l);
                    ly -= 11;
                }
                // Titre
                boolean recu = paiement != null;
                p.texteDroite(L - M, y - 14, GRAS, 16, ENCRE, recu ? "REÇU" : "FACTURE");
                p.texteDroite(L - M, y - 30, GRAS, 10, ENCRE, "N° " + (recu ? paiement.recu() : f.numero()));
                p.texteDroite(L - M, y - 43, NORMAL, 8.5f, GRIS, recu ? "Date : " + paiement.date().format(JJ_MM_AAAA)
                        : "Émise le " + f.emiseLe().format(JJ_MM_AAAA));
                if (!recu) {
                    p.texteDroite(L - M, y - 55, NORMAL, 8.5f, GRIS, "Échéance : " + f.echeance().format(JJ_MM_AAAA));
                }
                y = Math.min(ly, y - 66) - 10;
                p.cadre(M, y - 2, L - 2 * M, 2, null, BLEU);
                y -= 22;

                // Client
                float cw = 250;
                p.cadre(L - M - cw, y - 74, cw, 74, TRAIT, FOND);
                p.texte(L - M - cw + 12, y - 15, GRAS, 7.5f, GRIS, recu ? "REÇU DE" : "FACTURÉ À");
                p.texte(L - M - cw + 12, y - 31, GRAS, 11, ENCRE, cl.nom());
                float cy = y - 45;
                String lieu = String.join(", ", java.util.stream.Stream.of(cl.ville(), cl.pays()).filter(v -> v != null && !v.isBlank()).toList());
                for (String v : new String[]{lieu, cl.email(), cl.telephone()}) {
                    if (v != null && !v.isBlank() && cy > y - 74) {
                        p.texte(L - M - cw + 12, cy, NORMAL, 8.5f, GRIS, v);
                        cy -= 11;
                    }
                }
                if (recu) {
                    p.texte(M, y - 15, NORMAL, 8, GRIS, "Pour la facture");
                    p.texte(M, y - 29, GRAS, 10, ENCRE, f.numero());
                    p.texte(M, y - 47, NORMAL, 8, GRIS, "Mode de paiement");
                    p.texte(M, y - 61, GRAS, 10, ENCRE, paiement.modeLibelle() + (paiement.reference() != null ? "  (réf. " + paiement.reference() + ")" : ""));
                }
                y -= 96;

                // Lignes
                p.cadre(M, y - 22, L - 2 * M, 22, null, BLEU);
                p.texte(M + 10, y - 14.5f, GRAS, 9, Color.WHITE, "DÉSIGNATION");
                p.texteDroite(L - M - 10, y - 14.5f, GRAS, 9, Color.WHITE, "MONTANT");
                y -= 22;
                String designation = recu ? "Règlement - " + f.libelle() : f.libelle();
                List<String> lignes = couper(designation, NORMAL, 9.5f, L - 2 * M - 140);
                float hl = 14 + 12 * lignes.size();
                p.cadre(M, y - hl, L - 2 * M, hl, TRAIT, null);
                float ty = y - 16;
                for (String l : lignes) {
                    p.texte(M + 10, ty, NORMAL, 9.5f, ENCRE, l);
                    ty -= 12;
                }
                p.texteDroite(L - M - 10, y - 16, GRAS, 10, ENCRE, fcfa(recu ? paiement.montant() : f.montant()));
                y -= hl + 18;

                // Totaux
                float tx = L - M - 230;
                if (recu) {
                    ligne(p, tx, L - M, y, "Montant reçu", fcfa(paiement.montant())); y -= 16;
                    ligne(p, tx, L - M, y, "Montant de la facture", fcfa(f.montant())); y -= 16;
                    ligne(p, tx, L - M, y, "Total réglé à ce jour", fcfa(f.paye())); y -= 18;
                } else {
                    ligne(p, tx, L - M, y, "Total", fcfa(f.montant())); y -= 16;
                    ligne(p, tx, L - M, y, "Déjà réglé", fcfa(f.paye())); y -= 18;
                }
                p.cadre(tx - 10, y - 24, L - M - tx + 10, 26, BLEU, new Color(0xEE, 0xF1, 0xFD));
                p.texte(tx, y - 15, GRAS, 10, BLEU, "RESTE À PAYER");
                p.texteDroite(L - M - 10, y - 15, GRAS, 12, BLEU, fcfa(f.reste()));
                y -= 44;

                // Tampon d'état
                String etat = "ANNULEE".equals(f.statut()) ? "ANNULÉE" : "PAYEE".equals(f.statut()) ? "PAYÉE" : null;
                if (etat != null && !recu) {
                    Color c = "ANNULÉE".equals(etat) ? ROUGE : new Color(0x0B, 0x7A, 0x5C);
                    p.cadre(M, y - 30, 130, 30, c, null);
                    p.texteCentre(M + 65, y - 20, GRAS, 14, c, etat);
                    if (f.motifAnnulation() != null) {
                        p.texte(M + 142, y - 19, NORMAL, 8.5f, GRIS, "Motif : " + f.motifAnnulation());
                    }
                    y -= 44;
                }

                // Paiements reçus
                if (!recu && !f.paiements().isEmpty()) {
                    p.texte(M, y, GRAS, 10, ENCRE, "Paiements reçus");
                    y -= 14;
                    for (var pa : f.paiements()) {
                        p.texte(M, y, NORMAL, 8.5f, GRIS, pa.date().format(JJ_MM_AAAA) + "  -  reçu " + pa.recu() + "  -  " + pa.modeLibelle()
                                + (pa.reference() != null ? " (réf. " + pa.reference() + ")" : ""));
                        p.texteDroite(L - M, y, GRAS, 9, ENCRE, fcfa(pa.montant()));
                        y -= 13;
                    }
                    y -= 6;
                }
                if (!recu && f.reste() > 0) {
                    p.texte(M, y, NORMAL, 8.5f, GRIS, "Règlement par virement, Mobile Money ou espèces auprès de l'équipe " + em.nom()
                            + ", en rappelant le numéro de facture.");
                }
                pied(p, (recu ? "Reçu " + paiement.recu() : "Facture " + f.numero()) + " - " + em.nom()
                        + " - période du " + f.periodeDebut().format(JJ_MM_AAAA) + " au " + f.periodeFin().format(JJ_MM_AAAA));
            }
            return enregistrer(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String fcfa(long montant) {
        return String.format(Locale.ROOT, "%,d", montant).replace(',', ' ') + " FCFA";
    }

    // ── État des vacations ───────────────────────────────────────────────────────────────────

    public byte[] etatVacations(VacationService.Etat etat, List<mon_etab.ci.projet_mon_etab_v11.entity.HeureVacation> lignes, java.time.YearMonth mois) {
        var entete = carteService.entete();
        var e = etat.enseignant();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            Page p = new Page(doc, page);
            try {
                float y = enTete(p, entete);
                y = bandeau(p, y, "ÉTAT DES VACATIONS - " + VacationService.libelleMois(mois).toUpperCase(Locale.FRENCH), "Année scolaire " + entete.anneeScolaire());
                p.cadre(M, y - 46, L - 2 * M, 46, TRAIT, null);
                p.texte(M + 12, y - 18, NORMAL, 8, GRIS, "ENSEIGNANT VACATAIRE");
                p.texte(M + 12, y - 34, GRAS, 11, ENCRE, (e.getNom() == null ? "" : e.getNom().toUpperCase(Locale.FRENCH)) + " " + nn(e.getPrenom())
                        + (e.getNumeroMatricule() != null ? "   -   Matricule " + e.getNumeroMatricule() : ""));
                p.texteDroite(L - M - 12, y - 18, NORMAL, 8, GRIS, "TAUX HORAIRE");
                p.texteDroite(L - M - 12, y - 34, GRAS, 11, ENCRE, montants.f(etat.taux()));
                y -= 60;
                float[] w = {70, 120, 150, 60, 50, 65};
                String[] t = {"Date", "Classe", "Matière / objet", "Durée", "État", "Montant"};
                p.cadre(M, y - 18, L - 2 * M, 18, TRAIT, BLEU);
                float x = M;
                for (int i = 0; i < w.length; i++) {
                    if (i >= 3) p.texteDroite(x + w[i] - 6, y - 12, GRAS, 8, Color.WHITE, t[i]);
                    else p.texte(x + 6, y - 12, GRAS, 8, Color.WHITE, t[i]);
                    x += w[i];
                }
                y -= 18;
                int pagesLignes = 0;
                for (var h : lignes) {
                    if (y < 150) {
                        p.close();
                        PDPage suite = new PDPage(PDRectangle.A4);
                        doc.addPage(suite);
                        p = new Page(doc, suite);
                        y = PDRectangle.A4.getHeight() - M;
                    }
                    p.cadre(M, y - 16, L - 2 * M, 16, TRAIT, pagesLignes++ % 2 == 1 ? new Color(0xFA, 0xFA, 0xFB) : null);
                    float b = y - 11;
                    x = M;
                    p.texte(x + 6, b, NORMAL, 8.5f, ENCRE, h.getDate().format(JJ_MM_AAAA));
                    x += w[0];
                    p.texte(x + 6, b, NORMAL, 8.5f, ENCRE, h.getClasse() != null ? h.getClasse().getNom() : "-");
                    x += w[1];
                    p.texte(x + 6, b, NORMAL, 8.5f, ENCRE, couper(h.getMatiere() != null ? h.getMatiere().getNom() : nn(h.getLibelle()), NORMAL, 8.5f, w[2] - 10).get(0));
                    x += w[2];
                    p.texteDroite(x + w[3] - 6, b, NORMAL, 8.5f, ENCRE, duree(h.getMinutes()));
                    x += w[3];
                    p.texteDroite(x + w[4] - 6, b, NORMAL, 8, GRIS, h.getStatut().getLibelle());
                    x += w[4];
                    long m = h.getMontant() != null ? h.getMontant() : Math.round(h.getMinutes() * etat.taux() / 60.0);
                    p.texteDroite(x + w[5] - 6, b, GRAS, 8.5f, ENCRE, Montants.nombre(m));
                    y -= 16;
                }
                if (lignes.isEmpty()) {
                    p.cadre(M, y - 18, L - 2 * M, 18, TRAIT, null);
                    p.texte(M + 6, y - 12, ITALIQUE, 8.5f, GRIS, "Aucune séance relevée ce mois-ci.");
                    y -= 18;
                }
                y -= 12;
                float l3 = (L - 2 * M - 16) / 3;
                String[][] tot = {{"HEURES", duree((int) Math.round(etat.heures() * 60))}, {"VALIDÉ À PAYER", montants.f(etat.montantValide())},
                        {"DÉJÀ PAYÉ", montants.f(etat.montantPaye())}};
                for (int i = 0; i < 3; i++) {
                    float bx = M + i * (l3 + 8);
                    p.cadre(bx, y - 42, l3, 42, i == 1 ? BLEU : TRAIT, i == 1 ? new Color(0xEE, 0xF1, 0xFD) : null);
                    p.texte(bx + 10, y - 15, GRAS, 7.5f, GRIS, tot[i][0]);
                    p.texte(bx + 10, y - 33, GRAS, 13, ENCRE, tot[i][1]);
                }
                y -= 56;
                if (etat.minutesAValider() > 0) {
                    p.texte(M, y, ITALIQUE, 8.5f, ROUGE, duree(etat.minutesAValider()) + " restent à valider par la direction (non comptées dans le montant à payer).");
                    y -= 14;
                }
                signatures(p, y - 10, entete, "L'enseignant");
                pied(p, "État des vacations - " + nn(e.getPrenom()) + " " + nn(e.getNom()) + " - " + VacationService.libelleMois(mois));
            } finally {
                p.close();
            }
            return enregistrer(doc);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static String duree(int minutes) {
        return (minutes / 60) + " h" + (minutes % 60 > 0 ? String.format(" %02d", minutes % 60) : "");
    }

    // ── Avis de relance ──────────────────────────────────────────────────────────────────────

    public byte[] avisRelance(List<ScolariteService.Situation> situations, java.util.Map<Long, String> responsables) {
        var entete = carteService.entete();
        try (PDDocument doc = new PDDocument()) {
            for (var sit : situations) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (Page p = new Page(doc, page)) {
                    float y = enTete(p, entete);
                    y = bandeau(p, y, "AVIS DE RELANCE - FRAIS DE SCOLARITÉ", "Année scolaire " + entete.anneeScolaire());
                    String resp = responsables.getOrDefault(sit.eleveId(), "Madame, Monsieur");
                    p.texte(L - M - 220, y - 4, GRAS, 10, ENCRE, "À l'attention de");
                    p.texte(L - M - 220, y - 18, NORMAL, 10, ENCRE, resp);
                    y -= 46;
                    String eleve = (sit.nom() == null ? "" : sit.nom().toUpperCase(Locale.FRENCH)) + " " + nn(sit.prenom())
                            + (sit.classe() != null ? " (" + sit.classe() + ")" : "");
                    for (String par : List.of("Madame, Monsieur,",
                            "Sauf erreur de notre part, les frais de scolarité de l'élève " + eleve + " présentent à ce jour un montant échu non réglé de "
                                    + montants.f(sit.enRetard()) + ".",
                            "Nous vous remercions de bien vouloir régulariser cette situation dans les meilleurs délais auprès de l'économat, "
                                    + "par Mobile Money, virement ou paiement en ligne. Si vous avez déjà effectué ce paiement, merci de ne pas tenir compte de cet avis "
                                    + "et de nous présenter votre reçu.")) {
                        for (String l : couper(par, NORMAL, 10.5f, L - 2 * M)) {
                            p.texte(M, y, NORMAL, 10.5f, ENCRE, l);
                            y -= 15;
                        }
                        y -= 8;
                    }
                    y = tableauEcheances(p, y, sit);
                    p.texte(M, y, GRAS, 10.5f, ROUGE, "Montant échu à régler : " + montants.f(sit.enRetard()));
                    p.texte(M, y - 15, NORMAL, 9.5f, GRIS, "Reste total de l'année (échéances à venir comprises) : " + montants.f(sit.reste()));
                    p.texte(M, y - 40, NORMAL, 10.5f, ENCRE, "Veuillez agréer, Madame, Monsieur, nos salutations distinguées.");
                    signatures(p, y - 70, entete, null);
                    pied(p, "Avis édité le " + LocalDate.now().format(JJ_MM_AAAA) + " - " + eleve);
                }
            }
            return enregistrer(doc);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private float tableauEcheances(Page p, float y, ScolariteService.Situation sit) throws IOException {
        float[] w = {170, 100, 70, 61, 61, 61};
        String[] t = {"Frais", "Échéance", "Date limite", "Dû", "Réglé", "Reste"};
        p.cadre(M, y - 18, L - 2 * M, 18, TRAIT, BLEU);
        float x = M;
        for (int i = 0; i < w.length; i++) {
            if (i < 3) p.texte(x + 6, y - 12, GRAS, 8, Color.WHITE, t[i]);
            else p.texteDroite(x + w[i] - 6, y - 12, GRAS, 8, Color.WHITE, t[i]);
            x += w[i];
        }
        y -= 18;
        if (sit.echeances().isEmpty()) {
            p.cadre(M, y - 18, L - 2 * M, 18, TRAIT, null);
            p.texte(M + 6, y - 12, ITALIQUE, 8.5f, GRIS, "Aucun frais pour cet élève.");
            return y - 30;
        }
        for (var e : sit.echeances()) {
            p.cadre(M, y - 17, L - 2 * M, 17, TRAIT, e.enRetard() ? new Color(0xFD, 0xF3, 0xEF) : null);
            float b = y - 11.5f;
            x = M;
            p.texte(x + 6, b, GRAS, 8.5f, ENCRE, e.frais());
            x += w[0];
            p.texte(x + 6, b, NORMAL, 8.5f, ENCRE, e.tranche());
            x += w[1];
            p.texte(x + 6, b, NORMAL, 8.5f, e.enRetard() ? ROUGE : ENCRE, e.dateLimite().format(JJ_MM_AAAA));
            x += w[2];
            p.texteDroite(x + w[3] - 6, b, NORMAL, 8.5f, ENCRE, Montants.nombre(e.du()));
            x += w[3];
            p.texteDroite(x + w[4] - 6, b, NORMAL, 8.5f, ENCRE, Montants.nombre(e.paye()));
            x += w[4];
            p.texteDroite(x + w[5] - 6, b, GRAS, 8.5f, e.reste() > 0 ? (e.enRetard() ? ROUGE : ENCRE) : new Color(0x0B, 0x7A, 0x5C),
                    e.reste() > 0 ? Montants.nombre(e.reste()) : "Payé");
            y -= 17;
        }
        return y - 14;
    }

    // ── Éléments communs ─────────────────────────────────────────────────────────────────────

    /** En-tête officiel (République / ministère / DRENA en Côte d'Ivoire) et identité de l'établissement. */
    private float enTete(Page p, CarteScolaireService.Entete e) throws IOException {
        float y = H - M;
        if (e.ivoirien()) {
            float cg = M + 95, cd = L - M - 95;
            float yy = y - 8;
            for (String l : couper(e.ministere().toUpperCase(Locale.FRENCH), GRAS, 7, 190)) {
                p.texteCentre(cg, yy, GRAS, 7, ENCRE, l);
                yy -= 9;
            }
            if (e.directionRegionale() != null && !e.directionRegionale().isBlank()) {
                p.texteCentre(cg, yy - 2, NORMAL, 7, GRIS, e.directionRegionale().toUpperCase(Locale.FRENCH));
            }
            p.texteCentre(cd, y - 8, GRAS, 8, ENCRE, "RÉPUBLIQUE DE CÔTE D'IVOIRE");
            p.texteCentre(cd, y - 18, ITALIQUE, 7.5f, GRIS, "Union - Discipline - Travail");
            p.trait(cd - 20, y - 23, cd + 20, y - 23, GRIS);
            // Drapeau
            float fx = L / 2 - 15, fy = y - 24;
            p.cadre(fx, fy, 10, 20, null, new Color(0xF7, 0x7F, 0x00));
            p.cadre(fx + 10, fy, 10, 20, null, Color.WHITE);
            p.cadre(fx + 20, fy, 10, 20, null, new Color(0x00, 0x9E, 0x60));
            p.cadre(fx, fy, 30, 20, TRAIT, null);
            y -= 44;
        }
        p.texteCentre(L / 2, y - 6, GRAS, 13, BLEU, e.etablissement().toUpperCase(Locale.FRENCH));
        List<String> infos = new ArrayList<>();
        if (e.codeEtablissement() != null && !e.codeEtablissement().isBlank()) infos.add("Code " + e.codeEtablissement());
        if (e.adresse() != null && !e.adresse().isBlank()) infos.add(e.adresse() + (e.ville() != null && !e.ville().isBlank() ? ", " + e.ville() : ""));
        else if (e.ville() != null && !e.ville().isBlank()) infos.add(e.ville());
        if (e.telephone() != null && !e.telephone().isBlank()) infos.add("Tél. " + e.telephone());
        if (e.email() != null && !e.email().isBlank()) infos.add(e.email());
        if (!infos.isEmpty()) {
            p.texteCentre(L / 2, y - 19, NORMAL, 7.5f, GRIS, String.join("  -  ", infos));
        }
        // Liseré tricolore ou bleu
        float ly = y - 28;
        if (e.ivoirien()) {
            float t = (L - 2 * M) / 3;
            p.cadre(M, ly - 2, t, 2, null, new Color(0xF7, 0x7F, 0x00));
            p.cadre(M + 2 * t, ly - 2, t, 2, null, new Color(0x00, 0x9E, 0x60));
            p.trait(M + t, ly - 1, M + 2 * t, ly - 1, TRAIT);
        } else {
            p.cadre(M, ly - 2, L - 2 * M, 2, null, BLEU);
        }
        return ly - 12;
    }

    private float bandeau(Page p, float y, String titre, String droite) throws IOException {
        p.cadre(M, y - 22, L - 2 * M, 22, null, BLEU);
        p.texte(M + 10, y - 14.5f, GRAS, 10.5f, Color.WHITE, titre);
        p.texteDroite(L - M - 10, y - 14.5f, GRAS, 9, Color.WHITE, droite);
        return y - 32;
    }

    private void signatures(Page p, float y, CarteScolaireService.Entete e, String gauche) throws IOException {
        float d = L - M - 190;
        p.texte(d, y, NORMAL, 9, ENCRE, "Fait à " + (e.ville() != null && !e.ville().isBlank() ? e.ville() : "..............")
                + ", le " + LocalDate.now().format(JJ_MM_AAAA));
        p.texte(d, y - 14, GRAS, 9, ENCRE, "Le Chef d'établissement");
        p.cadre(d + 120, y - 74, 54, 54, TRAIT, null); // emplacement du cachet
        if (gauche != null) {
            p.texte(M, y - 14, GRAS, 9, ENCRE, gauche);
            p.trait(M, y - 60, M + 160, y - 60, TRAIT);
        }
    }

    private void pied(Page p, String texte) throws IOException {
        p.trait(M, M + 8, L - M, M + 8, TRAIT);
        p.texte(M, M - 2, NORMAL, 7, GRIS, texte);
        p.texteDroite(L - M, M - 2, NORMAL, 7, GRIS, "Smart Academy");
    }

    private void champ(Page p, float x, float y, String libelle, String valeur, boolean gras) throws IOException {
        p.texte(x, y, NORMAL, 7, GRIS, libelle.toUpperCase(Locale.FRENCH));
        p.texte(x + 72, y, gras ? GRAS : NORMAL, 9.5f, ENCRE, valeur);
    }

    private void ligne(Page p, float x, float xd, float y, String libelle, String valeur) throws IOException {
        p.texte(x, y, NORMAL, 8.5f, GRIS, libelle);
        p.texteDroite(xd, y, GRAS, 9, ENCRE, valeur);
    }

    private boolean image(Page p, PDDocument doc, String photoPath, float x, float y, float w, float h) {
        if (photoPath == null || !photoPath.contains("/")) {
            return false;
        }
        try {
            var f = photoService.fichier(photoPath.substring(0, photoPath.indexOf('/')), photoPath.substring(photoPath.indexOf('/') + 1));
            if (f == null || !Files.isRegularFile(f)) {
                return false;
            }
            PDImageXObject img = PDImageXObject.createFromFileByContent(f.toFile(), doc);
            // Recadrage « cover » approximatif : on garde les proportions dans le cadre
            float ratio = Math.min(w / img.getWidth(), h / img.getHeight());
            float iw = img.getWidth() * ratio, ih = img.getHeight() * ratio;
            p.cs.drawImage(img, x + (w - iw) / 2, y + (h - ih) / 2, iw, ih);
            p.cadre(x, y, w, h, TRAIT, null);
            return true;
        } catch (Exception e) {
            log.debug("Photo illisible pour le PDF : {}", photoPath, e);
            return false;
        }
    }

    private static byte[] enregistrer(PDDocument doc) throws IOException {
        var out = new ByteArrayOutputStream();
        doc.save(out);
        return out.toByteArray();
    }

    // ── Mise en forme des valeurs ────────────────────────────────────────────────────────────

    static String note(Double v) {
        return v == null ? "-" : String.format(Locale.FRENCH, "%.2f", v);
    }

    static String coef(double c) {
        return c == Math.rint(c) ? String.valueOf((long) c) : String.format(Locale.FRENCH, "%.1f", c);
    }

    static String rang(Integer r) {
        return r == null ? "-" : r + (r == 1 ? "er" : "e");
    }

    private static String nn(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }

    private static String initiales(String prenom, String nom) {
        return ((prenom != null && !prenom.isEmpty() ? prenom.substring(0, 1) : "") + (nom != null && !nom.isEmpty() ? nom.substring(0, 1) : "")).toUpperCase(Locale.FRENCH);
    }

    /** Texte compatible avec les polices standard du PDF (WinAnsi) : remplace ou retire les caractères non pris en charge. */
    static String propre(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace('’', '\'').replace('‘', '\'').replace('–', '-').replace('—', '-')
                .replace(' ', ' ').replace(' ', ' ').replace("…", "...").replace('“', '"').replace('”', '"');
        StringBuilder sb = new StringBuilder();
        for (char ch : t.toCharArray()) {
            if (ch < 256 && ch != '\t' && (ch >= 32 || ch == ' ')) {
                sb.append(ch);
            } else if (ch == 'Œ' || ch == 'œ' || ch == '€') {
                sb.append(ch); // Œ, œ, € existent en WinAnsi
            } else {
                String base = Normalizer.normalize(String.valueOf(ch), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
                if (!base.isEmpty() && base.charAt(0) < 256) {
                    sb.append(base.charAt(0));
                }
            }
        }
        return sb.toString();
    }

    static List<String> couper(String texte, PDFont font, float taille, float largeur) throws IOException {
        List<String> lignes = new ArrayList<>();
        StringBuilder cour = new StringBuilder();
        for (String mot : propre(texte).split(" ")) {
            String essai = cour.isEmpty() ? mot : cour + " " + mot;
            if (font.getStringWidth(essai) / 1000 * taille > largeur && !cour.isEmpty()) {
                lignes.add(cour.toString());
                cour = new StringBuilder(mot);
            } else {
                cour = new StringBuilder(essai);
            }
        }
        if (!cour.isEmpty()) {
            lignes.add(cour.toString());
        }
        return lignes;
    }

    /** Petit outil de dessin sur une page (coordonnées PDF : origine en bas à gauche). */
    private static final class Page implements AutoCloseable {
        final PDPageContentStream cs;

        Page(PDDocument doc, PDPage page) throws IOException {
            this.cs = new PDPageContentStream(doc, page);
        }

        void texte(float x, float y, PDFont f, float t, Color c, String s) throws IOException {
            String txt = propre(s);
            if (txt.isEmpty()) {
                return;
            }
            cs.beginText();
            cs.setFont(f, t);
            cs.setNonStrokingColor(c);
            cs.newLineAtOffset(x, y);
            cs.showText(txt);
            cs.endText();
        }

        void texteCentre(float cx, float y, PDFont f, float t, Color c, String s) throws IOException {
            texte(cx - f.getStringWidth(propre(s)) / 1000 * t / 2, y, f, t, c, s);
        }

        void texteDroite(float xd, float y, PDFont f, float t, Color c, String s) throws IOException {
            texte(xd - f.getStringWidth(propre(s)) / 1000 * t, y, f, t, c, s);
        }

        void cadre(float x, float y, float w, float h, Color bord, Color fond) throws IOException {
            if (fond != null) {
                cs.setNonStrokingColor(fond);
                cs.addRect(x, y, w, h);
                cs.fill();
            }
            if (bord != null) {
                cs.setStrokingColor(bord);
                cs.setLineWidth(0.6f);
                cs.addRect(x, y, w, h);
                cs.stroke();
            }
        }

        void trait(float x1, float y1, float x2, float y2, Color c) throws IOException {
            cs.setStrokingColor(c);
            cs.setLineWidth(0.6f);
            cs.moveTo(x1, y1);
            cs.lineTo(x2, y2);
            cs.stroke();
        }

        @Override
        public void close() throws IOException {
            cs.close();
        }
    }
}
