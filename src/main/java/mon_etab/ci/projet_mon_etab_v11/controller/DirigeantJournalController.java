package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.JournalAction;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Journal des actions (chef d'établissement). */
@Controller
@RequestMapping("/dirigeant/journal")
@RequiredArgsConstructor
public class DirigeantJournalController {

    private final JournalService journal;

    private List<JournalAction> lignes(LocalDate du, LocalDate au, DomaineJournal domaine, String q) {
        return journal.rechercher(du, au, domaine, q);
    }

    @GetMapping
    public String index(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                        @RequestParam(required = false) DomaineJournal domaine, @RequestParam(required = false) String q, Model model) {
        LocalDate fin = au != null ? au : LocalDate.now();
        LocalDate debut = du != null ? du : fin.minusDays(6);
        if (debut.isAfter(fin)) debut = fin;
        var toutes = lignes(debut, fin, domaine, q);
        model.addAttribute("lignes", toutes.size() > 500 ? toutes.subList(0, 500) : toutes);
        model.addAttribute("total", toutes.size());
        model.addAttribute("du", debut);
        model.addAttribute("au", fin);
        model.addAttribute("domaine", domaine);
        model.addAttribute("q", q);
        model.addAttribute("domaines", DomaineJournal.values());
        // Échecs de connexion des dernières 24 h, par identifiant
        Map<String, Long> echecs = lignes(LocalDate.now().minusDays(1), LocalDate.now(), DomaineJournal.CONNEXION, null).stream()
                .filter(j -> "Échec de connexion".equals(j.getAction()) && j.getQuand().isAfter(java.time.LocalDateTime.now().minusHours(24)))
                .collect(Collectors.groupingBy(JournalAction::getAuteur, java.util.TreeMap::new, Collectors.counting()));
        model.addAttribute("echecs", echecs);
        return "dirigeant/journal";
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> export(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                                         @RequestParam(required = false) DomaineJournal domaine, @RequestParam(required = false) String q) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        StringBuilder csv = new StringBuilder("﻿Date;Auteur;Nom;Rôle;Domaine;Action;Détail;Adresse IP\r\n");
        for (JournalAction j : lignes(du, au, domaine, q)) {
            csv.append(j.getQuand().format(f)).append(';').append(c(j.getAuteur())).append(';').append(c(j.getNomAuteur())).append(';')
                    .append(c(j.getRole())).append(';').append(c(j.getDomaine().getLibelle())).append(';').append(c(j.getAction())).append(';')
                    .append(c(j.getDetail())).append(';').append(c(j.getIp())).append("\r\n");
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("journal-des-actions-" + du + "-" + au + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Champ CSV : point-virgule et guillemets neutralisés, formules de tableur désamorcées. */
    static String c(String s) {
        if (s == null) return "";
        String t = s.replace("\r", " ").replace("\n", " ");
        if (!t.isEmpty() && "=+-@".indexOf(t.charAt(0)) >= 0) t = "'" + t;
        return t.contains(";") || t.contains("\"") ? "\"" + t.replace("\"", "\"\"") + "\"" : t;
    }
}
