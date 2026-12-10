package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.BulletinService;
import mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire;
import mon_etab.ci.projet_mon_etab_v11.service.DocumentPdfService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;

/**
 * Documents officiels : bulletins (PDF), certificats de scolarité (PDF), listes de classe (CSV).
 * La direction les édite à tout moment ; élèves et parents téléchargent le bulletin d'une période
 * une fois celle-ci verrouillée (notes définitives).
 */
@Controller
@RequiredArgsConstructor
public class DocumentController {

    private final BulletinService bulletinService;
    private final DocumentPdfService pdfService;
    private final CalendrierScolaire calendrier;
    private final ClasseRepository classeRepository;
    private final EleveRepository eleveRepository;
    private final ParentRepository parentRepository;

    // ── Direction ────────────────────────────────────────────────────────────────────────────

    @GetMapping("/dirigeant/bulletins")
    public String bulletins(@RequestParam(name = "classe", required = false) Long classeId,
                            @RequestParam(name = "periode", required = false) Integer periode, Model model) {
        var classes = classeRepository.findAll().stream().sorted(Comparator.comparing(c -> c.getNom().toLowerCase())).toList();
        int p = periode != null ? periode : calendrier.getPeriodeCourante().ordre();
        Trimestre t = trimestre(p);
        if (classeId == null && !classes.isEmpty()) {
            classeId = classes.get(0).getId();
        }
        model.addAttribute("classes", classes);
        model.addAttribute("classeId", classeId);
        model.addAttribute("periode", p);
        model.addAttribute("periodeInfo", calendrier.periode(t));
        model.addAttribute("bulletins", classeId != null ? bulletinService.bulletinsClasse(classeId, t) : List.of());
        return "dirigeant/bulletins";
    }

    @GetMapping("/dirigeant/bulletins/classe/{classeId}/pdf")
    public ResponseEntity<byte[]> bulletinsClassePdf(@PathVariable Long classeId, @RequestParam int periode) {
        var classe = classeRepository.findById(classeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var bulletins = bulletinService.bulletinsClasse(classeId, trimestre(periode));
        return pdf(pdfService.bulletins(bulletins), "bulletins-" + classe.getNom() + "-" + calendrier.libelle(trimestre(periode)));
    }

    @GetMapping("/dirigeant/bulletins/eleve/{eleveId}/pdf")
    public ResponseEntity<byte[]> bulletinElevePdf(@PathVariable Long eleveId, @RequestParam int periode) {
        return bulletinPdf(eleveId, periode);
    }

    @GetMapping("/dirigeant/eleves/{eleveId}/certificat")
    public ResponseEntity<byte[]> certificatDirection(@PathVariable Long eleveId) {
        return certificat(eleveRepository.findById(eleveId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    /** Liste de classe pour Excel (séparateur « ; », UTF-8 avec BOM). */
    @GetMapping("/dirigeant/classes/{classeId}/liste.csv")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> listeClasse(@PathVariable Long classeId) {
        var classe = classeRepository.findById(classeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        StringBuilder csv = new StringBuilder("﻿N°;Nom;Prénoms;Sexe;Date de naissance;Lieu de naissance;Matricule;Parent;Téléphone parent\r\n");
        int i = 1;
        for (Eleve e : eleveRepository.findByClasse(classe).stream()
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER)).toList()) {
            csv.append(i++).append(';').append(cell(e.getNom())).append(';').append(cell(e.getPrenom())).append(';').append(cell(e.getSexe()))
                    .append(';').append(e.getDateNaissance() != null ? e.getDateNaissance().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "")
                    .append(';').append(cell(e.getLieuNaissance())).append(';').append(cell(e.getMatricule() != null ? e.getMatricule() : e.getEleveCode()))
                    .append(';').append(e.getParent() != null ? cell(e.getParent().getPrenom() + " " + e.getParent().getNom()) : "")
                    .append(';').append(e.getParent() != null ? cell(e.getParent().getTelephone()) : "").append("\r\n");
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("liste-" + fichier(classe.getNom()) + ".csv", StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    // ── Élève ────────────────────────────────────────────────────────────────────────────────

    @GetMapping("/eleve/bulletin/pdf")
    public ResponseEntity<byte[]> bulletinEleve(@RequestParam int periode, Principal principal) {
        Eleve e = eleveRepository.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        exigerPeriodeClose(periode);
        return bulletinPdf(e.getId(), periode);
    }

    @GetMapping("/eleve/certificat")
    public ResponseEntity<byte[]> certificatEleve(Principal principal) {
        return certificat(eleveRepository.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN)));
    }

    // ── Parent ───────────────────────────────────────────────────────────────────────────────

    @GetMapping("/parent/enfant/{eleveId}/bulletin/pdf")
    public ResponseEntity<byte[]> bulletinParent(@PathVariable Long eleveId, @RequestParam int periode, Principal principal) {
        Eleve e = enfantDuParent(eleveId, principal);
        exigerPeriodeClose(periode);
        return bulletinPdf(e.getId(), periode);
    }

    @GetMapping("/parent/enfant/{eleveId}/certificat")
    public ResponseEntity<byte[]> certificatParent(@PathVariable Long eleveId, Principal principal) {
        return certificat(enfantDuParent(eleveId, principal));
    }

    // ── Outils ───────────────────────────────────────────────────────────────────────────────

    private Eleve enfantDuParent(Long eleveId, Principal principal) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean admin = principal instanceof org.springframework.security.core.Authentication a
                && a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_ADMIN"));
        boolean parent = e.getParent() != null && parentRepository.findByEmail(principal.getName())
                .map(p -> p.getId().equals(e.getParent().getId())).orElse(false);
        if (!admin && !parent) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return e;
    }

    private void exigerPeriodeClose(int periode) {
        var p = calendrier.periode(trimestre(periode));
        if (p == null || !p.verrouillee()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Le bulletin sera disponible à la clôture de la période.");
        }
    }

    private ResponseEntity<byte[]> bulletinPdf(Long eleveId, int periode) {
        try {
            var b = bulletinService.bulletin(eleveId, trimestre(periode));
            return pdf(pdfService.bulletins(List.of(b)), "bulletin-" + b.nom() + "-" + b.prenom() + "-" + b.libellePeriode());
        } catch (IllegalStateException | IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private ResponseEntity<byte[]> certificat(Eleve e) {
        if (e.getClasse() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'élève n'est inscrit dans aucune classe.");
        }
        var c = new DocumentPdfService.Certificat(e.getNom(), e.getPrenom(), e.getSexe(), e.getDateNaissance(), e.getLieuNaissance(),
                e.getMatricule() != null ? e.getMatricule() : e.getEleveCode(), e.getClasse().getNom());
        return pdf(pdfService.certificat(c), "certificat-scolarite-" + e.getNom() + "-" + e.getPrenom());
    }

    private Trimestre trimestre(int periode) {
        if (periode < 1 || periode > calendrier.getNombrePeriodes()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Période inconnue.");
        }
        return Trimestre.values()[periode - 1];
    }

    private static ResponseEntity<byte[]> pdf(byte[] contenu, String nom) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(fichier(nom) + ".pdf", StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(contenu);
    }

    private static String fichier(String nom) {
        return Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9-]+", "-").replaceAll("-+", "-").replaceAll("^-|-$", "").toLowerCase();
    }

    private static String cell(String v) {
        if (v == null) {
            return "";
        }
        String s = v.replace("\"", "\"\"");
        // Neutralise les formules (=, +, -, @) à l'ouverture dans un tableur
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return s.contains(";") || s.contains("\"") || s.contains("\n") ? "\"" + s + "\"" : s;
    }
}
