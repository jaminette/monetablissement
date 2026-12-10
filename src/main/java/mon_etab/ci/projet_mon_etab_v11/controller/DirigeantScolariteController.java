package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Paiement;
import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeFrais;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.service.DocumentPdfService;
import mon_etab.ci.projet_mon_etab_v11.service.Montants;
import mon_etab.ci.projet_mon_etab_v11.service.RelanceService;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Direction : frais de l'année, encaissements, reçus, remises, impayés et relances, journal de caisse. */
@Controller
@RequestMapping("/dirigeant/scolarite")
@RequiredArgsConstructor
public class DirigeantScolariteController {

    private final ScolariteService scolarite;
    private final RelanceService relances;
    private final DocumentPdfService pdf;
    private final ClasseRepository classeRepository;
    private final EleveRepository eleveRepository;

    // ── Tableau de bord et liste des familles ────────────────────────────────────────────────

    @GetMapping
    public String index(@RequestParam(name = "classe", required = false) Long classeId,
                        @RequestParam(name = "filtre", defaultValue = "tous") String filtre, Model model) {
        model.addAttribute("tdb", scolarite.tableauDeBord());
        var sits = scolarite.situationsInscrits(classeId).stream()
                .filter(s -> switch (filtre) {
                    case "retard" -> s.enRetard() > 0;
                    case "solde" -> s.reste() == 0 && s.du() > 0;
                    default -> true;
                }).toList();
        model.addAttribute("situations", sits);
        model.addAttribute("classes", classesTriees());
        model.addAttribute("classeId", classeId);
        model.addAttribute("filtre", filtre);
        model.addAttribute("nbFrais", scolarite.frais().size());
        model.addAttribute("emailDisponible", relances.emailDisponible());
        model.addAttribute("annee", scolarite.annee().getLibelle());
        return "dirigeant/scolarite";
    }

    // ── Frais ────────────────────────────────────────────────────────────────────────────────

    @GetMapping("/frais")
    public String frais(Model model) {
        model.addAttribute("frais", scolarite.frais());
        model.addAttribute("annee", scolarite.annee().getLibelle());
        return "dirigeant/scolarite-frais";
    }

    @GetMapping({"/frais/nouveau", "/frais/{id}/modifier"})
    public String fraisForm(@PathVariable(required = false) Long id, Model model) {
        model.addAttribute("f", id != null ? scolarite.fraisParId(id) : null);
        model.addAttribute("types", TypeFrais.values());
        model.addAttribute("classes", classesTriees());
        model.addAttribute("annee", scolarite.annee());
        return "dirigeant/scolarite-frais-form";
    }

    @PostMapping("/frais")
    public String enregistrerFrais(@RequestParam(required = false) Long id, @RequestParam String libelle, @RequestParam TypeFrais type,
                                   @RequestParam(required = false) Long classeId, @RequestParam(defaultValue = "false") boolean obligatoire,
                                   @RequestParam(name = "trancheLibelle", required = false) List<String> libelles,
                                   @RequestParam(name = "trancheMontant", required = false) List<String> montantsSaisis,
                                   @RequestParam(name = "trancheDate", required = false) List<String> dates) {
        try {
            List<ScolariteService.Tranche> tranches = new ArrayList<>();
            int n = montantsSaisis == null ? 0 : montantsSaisis.size();
            for (int i = 0; i < n; i++) {
                String m = montantsSaisis.get(i) == null ? "" : montantsSaisis.get(i).replaceAll("[^0-9]", "");
                String d = dates != null && i < dates.size() ? dates.get(i) : "";
                if (m.isEmpty() && (d == null || d.isBlank())) {
                    continue;
                }
                tranches.add(new ScolariteService.Tranche(libelles != null && i < libelles.size() ? libelles.get(i) : null,
                        m.isEmpty() ? 0 : Long.parseLong(m), d == null || d.isBlank() ? null : LocalDate.parse(d)));
            }
            scolarite.enregistrerFrais(id, libelle, type, classeId, obligatoire, tranches);
            return Redirections.message("/dirigeant/scolarite/frais", "success", "Frais « " + libelle.trim() + " » enregistré.");
        } catch (RuntimeException e) {
            return Redirections.message(id != null ? "/dirigeant/scolarite/frais/" + id + "/modifier" : "/dirigeant/scolarite/frais/nouveau", "error", e.getMessage());
        }
    }

    @PostMapping("/frais/{id}/supprimer")
    public String supprimerFrais(@PathVariable Long id) {
        try {
            scolarite.supprimerFrais(id);
            return Redirections.message("/dirigeant/scolarite/frais", "success", "Frais supprimé.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/scolarite/frais", "error", e.getMessage());
        }
    }

    @PostMapping("/frais/copier")
    public String copierFrais() {
        try {
            int n = scolarite.copierAnneePrecedente();
            return Redirections.message("/dirigeant/scolarite/frais", "success", n + " frais repris de l'année précédente. Vérifiez les montants et les dates.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/scolarite/frais", "error", e.getMessage());
        }
    }

    // ── Fiche élève : encaisser, remises, paiements ──────────────────────────────────────────

    @GetMapping("/eleves/{id}")
    public String fiche(@PathVariable Long id, @RequestParam(name = "recu", required = false) Long recu, Model model) {
        var eleve = eleveRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        model.addAttribute("eleve", eleve);
        model.addAttribute("sit", scolarite.situation(id));
        model.addAttribute("paiements", scolarite.paiements(id));
        model.addAttribute("frais", scolarite.frais());
        model.addAttribute("ajustements", scolarite.ajustements(id));
        model.addAttribute("modes", ModePaiement.values());
        model.addAttribute("relances", relances.historique(id));
        model.addAttribute("recu", recu);
        model.addAttribute("payeurDefaut", eleve.getParent() != null ? eleve.getParent().getPrenom() + " " + eleve.getParent().getNom() : "");
        return "dirigeant/scolarite-eleve";
    }

    @PostMapping("/eleves/{id}/encaisser")
    public String encaisser(@PathVariable Long id, @RequestParam String montant, @RequestParam ModePaiement mode,
                            @RequestParam(required = false) String reference, @RequestParam(required = false) Long fraisId,
                            @RequestParam(required = false) String payeur, Principal principal) {
        try {
            String m = montant == null ? "" : montant.replaceAll("[^0-9]", "");
            Paiement p = scolarite.encaisser(id, m.isEmpty() ? 0 : Long.parseLong(m), mode, reference, fraisId, payeur, principal.getName());
            return "redirect:/dirigeant/scolarite/eleves/" + id + "?recu=" + p.getId() + "&success="
                    + java.net.URLEncoder.encode("Paiement enregistré : reçu " + p.getNumero() + ".", StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/scolarite/eleves/" + id, "error", e.getMessage());
        }
    }

    @PostMapping("/eleves/{id}/ajuster")
    public String ajuster(@PathVariable Long id, @RequestParam Long fraisId, @RequestParam(defaultValue = "0") String remise,
                          @RequestParam(required = false) String motif, @RequestParam(defaultValue = "false") boolean souscrit) {
        try {
            String r = remise == null ? "" : remise.replaceAll("[^0-9]", "");
            scolarite.ajuster(id, fraisId, r.isEmpty() ? 0 : Long.parseLong(r), motif, souscrit);
            return Redirections.message("/dirigeant/scolarite/eleves/" + id, "success", "Situation mise à jour.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/scolarite/eleves/" + id, "error", e.getMessage());
        }
    }

    @PostMapping("/paiements/{id}/annuler")
    public String annuler(@PathVariable Long id, @RequestParam String motif, Principal principal) {
        Long eleveId = scolarite.paiementParId(id).getEleve().getId();
        try {
            scolarite.annuler(id, motif, principal.getName());
            return Redirections.message("/dirigeant/scolarite/eleves/" + eleveId, "success", "Paiement annulé.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/scolarite/eleves/" + eleveId, "error", e.getMessage());
        }
    }

    @GetMapping("/paiements/{id}/recu")
    public ResponseEntity<byte[]> recu(@PathVariable Long id) {
        Paiement p = scolarite.paiementParId(id);
        return pdf(pdf.recu(p, scolarite.situation(p.getEleve().getId())), "recu-" + p.getNumero());
    }

    // ── Relances ─────────────────────────────────────────────────────────────────────────────

    @PostMapping("/relances")
    public String relancer(@RequestParam(name = "eleve", required = false) List<Long> eleves,
                           @RequestParam(name = "classe", required = false) Long classeId, Principal principal) {
        List<Long> ids = eleves != null && !eleves.isEmpty() ? eleves
                : classeId != null ? scolarite.situationsInscrits(classeId).stream().map(ScolariteService.Situation::eleveId).toList() : List.of();
        var r = relances.relancer(ids, principal.getName());
        String retour = eleves != null && eleves.size() == 1 ? "/dirigeant/scolarite/eleves/" + eleves.get(0)
                : "/dirigeant/scolarite?filtre=retard" + (classeId != null ? "&classe=" + classeId : "");
        if (r.emails() == 0 && r.sansEmail() == 0) {
            return Redirections.message(retour, "success", "Aucune famille en retard de paiement.");
        }
        String msg = r.emails() + " relance(s) envoyée(s) par e-mail."
                + (r.sansEmail() > 0 ? " " + r.sansEmail() + " famille(s) sans e-mail : imprimez les avis de relance." : "");
        return Redirections.message(retour, "success", msg);
    }

    @GetMapping("/relances/avis")
    public ResponseEntity<byte[]> avis(@RequestParam(name = "eleve", required = false) Long eleveId,
                                       @RequestParam(name = "classe", required = false) Long classeId) {
        List<Long> ids = eleveId != null ? List.of(eleveId)
                : scolarite.situationsInscrits(classeId).stream().map(ScolariteService.Situation::eleveId).toList();
        var sits = relances.enRetard(ids);
        if (sits.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucune famille en retard de paiement.");
        }
        return pdf(pdf.avisRelance(sits, relances.responsables(sits.stream().map(ScolariteService.Situation::eleveId).toList())), "avis-de-relance");
    }

    // ── Journal de caisse ────────────────────────────────────────────────────────────────────

    @GetMapping("/journal")
    public String journal(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au, Model model) {
        LocalDate fin = au != null ? au : LocalDate.now(), debut = du != null ? du : fin.withDayOfMonth(1);
        List<Paiement> ps = scolarite.journal(debut, fin);
        Map<ModePaiement, Long> parMode = new EnumMap<>(ModePaiement.class);
        ps.stream().filter(p -> !p.isAnnule()).forEach(p -> parMode.merge(p.getMode(), p.getMontant(), Long::sum));
        model.addAttribute("paiements", ps);
        model.addAttribute("du", debut);
        model.addAttribute("au", fin);
        model.addAttribute("parMode", parMode);
        model.addAttribute("total", parMode.values().stream().mapToLong(Long::longValue).sum());
        return "dirigeant/scolarite-journal";
    }

    @GetMapping("/journal.csv")
    public ResponseEntity<byte[]> journalCsv(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        StringBuilder csv = new StringBuilder("﻿Date;Reçu;Élève;Classe;Objet;Mode;Référence;Montant;Encaissé par;Statut\r\n");
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (Paiement p : scolarite.journal(du, au)) {
            csv.append(p.getDatePaiement().format(f)).append(';').append(p.getNumero()).append(';')
                    .append(cell(p.getEleve().getPrenom() + " " + p.getEleve().getNom())).append(';')
                    .append(cell(p.getEleve().getClasse() != null ? p.getEleve().getClasse().getNom() : "")).append(';')
                    .append(cell(p.getFrais() != null ? p.getFrais().getLibelle() : "Scolarité")).append(';')
                    .append(p.getMode().getLibelle()).append(';').append(cell(p.getReference())).append(';')
                    .append(p.getMontant()).append(';').append(cell(p.getEncaissePar())).append(';')
                    .append(p.isAnnule() ? "Annulé" : "Valide").append("\r\n");
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("journal-de-caisse-" + du + "-" + au + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    // ── Outils ───────────────────────────────────────────────────────────────────────────────

    private List<mon_etab.ci.projet_mon_etab_v11.entity.Classe> classesTriees() {
        return classeRepository.findAll().stream().sorted(Comparator.comparing(c -> c.getNom().toLowerCase())).toList();
    }

    static ResponseEntity<byte[]> pdf(byte[] contenu, String nom) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(nom.replaceAll("[^A-Za-z0-9-]", "-") + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF).body(contenu);
    }

    private static String cell(String v) {
        if (v == null) {
            return "";
        }
        String s = v.replace("\"", "\"\"");
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return s.contains(";") || s.contains("\"") ? "\"" + s + "\"" : s;
    }
}
