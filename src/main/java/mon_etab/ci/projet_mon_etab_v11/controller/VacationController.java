package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.service.DocumentPdfService;
import mon_etab.ci.projet_mon_etab_v11.service.VacationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;

/** Vacations : relevé, validation et paiement (direction) ; consultation par l'enseignant. */
@Controller
@RequiredArgsConstructor
public class VacationController {

    private final VacationService vacations;
    private final DocumentPdfService pdf;
    private final EnseignantRepository enseignantRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;

    private static YearMonth mois(String m) {
        try {
            return m == null || m.isBlank() ? YearMonth.now() : YearMonth.parse(m);
        } catch (RuntimeException e) {
            return YearMonth.now();
        }
    }

    @GetMapping("/dirigeant/vacations")
    public String index(@RequestParam(required = false) String mois, Model model) {
        YearMonth m = mois(mois);
        model.addAttribute("mois", m);
        model.addAttribute("libelleMois", VacationService.libelleMois(m));
        model.addAttribute("etats", vacations.etats(m));
        model.addAttribute("enseignants", vacations.enseignants());
        return "dirigeant/vacations";
    }

    @PostMapping("/dirigeant/vacations/statut")
    public String statut(@RequestParam Long enseignantId, @RequestParam(defaultValue = "false") boolean vacataire,
                         @RequestParam(required = false) Long taux, @RequestParam(required = false) String mois) {
        String retour = "/dirigeant/vacations?mois=" + mois(mois);
        try {
            vacations.definirStatut(enseignantId, vacataire, taux);
            return Redirections.message(retour, "success", vacataire ? "Enseignant enregistré comme vacataire." : "Enseignant enregistré comme permanent.");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    @PostMapping("/dirigeant/vacations/generer")
    public String generer(@RequestParam String mois) {
        YearMonth m = mois(mois);
        int n = vacations.generer(m);
        return Redirections.message("/dirigeant/vacations?mois=" + m, "success",
                n == 0 ? "Aucune nouvelle séance à relever." : n + " séance(s) relevée(s) depuis l'emploi du temps : vérifiez-les avant de valider.");
    }

    @GetMapping("/dirigeant/vacations/{enseignantId}")
    public String detail(@PathVariable Long enseignantId, @RequestParam(required = false) String mois, Model model) {
        YearMonth m = mois(mois);
        model.addAttribute("mois", m);
        model.addAttribute("libelleMois", VacationService.libelleMois(m));
        model.addAttribute("etat", vacations.etat(enseignantId, m));
        model.addAttribute("lignes", vacations.lignes(enseignantId, m));
        model.addAttribute("classes", classeRepository.findAll().stream().sorted(Comparator.comparing(c -> c.getNom().toLowerCase())).toList());
        model.addAttribute("matieres", matiereRepository.findAll().stream().sorted(Comparator.comparing(x -> x.getNom().toLowerCase())).toList());
        model.addAttribute("aujourdhui", LocalDate.now());
        return "dirigeant/vacation";
    }

    @PostMapping("/dirigeant/vacations/{enseignantId}/ajouter")
    public String ajouter(@PathVariable Long enseignantId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          @RequestParam(required = false) Long classeId, @RequestParam(required = false) Long matiereId,
                          @RequestParam int minutes, @RequestParam(required = false) String libelle) {
        String retour = "/dirigeant/vacations/" + enseignantId + "?mois=" + YearMonth.from(date);
        try {
            vacations.ajouter(enseignantId, date, classeId, matiereId, minutes, libelle);
            return Redirections.message(retour, "success", "Séance ajoutée.");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    @PostMapping("/dirigeant/vacations/lignes/{id}/supprimer")
    public String supprimer(@PathVariable Long id, @RequestParam Long enseignantId, @RequestParam String mois) {
        String retour = "/dirigeant/vacations/" + enseignantId + "?mois=" + mois(mois);
        try {
            vacations.supprimer(id);
            return Redirections.message(retour, "success", "Séance retirée.");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    @PostMapping("/dirigeant/vacations/{enseignantId}/valider")
    public String valider(@PathVariable Long enseignantId, @RequestParam String mois, Principal principal) {
        String retour = "/dirigeant/vacations/" + enseignantId + "?mois=" + mois(mois);
        try {
            int n = vacations.valider(enseignantId, mois(mois), principal.getName());
            return Redirections.message(retour, "success", n + " séance(s) validée(s).");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    @PostMapping("/dirigeant/vacations/{enseignantId}/payer")
    public String payer(@PathVariable Long enseignantId, @RequestParam String mois, @RequestParam(required = false) String reference) {
        String retour = "/dirigeant/vacations/" + enseignantId + "?mois=" + mois(mois);
        try {
            vacations.payer(enseignantId, mois(mois), reference);
            return Redirections.message(retour, "success", "Vacations du mois marquées payées ; l'enseignant est prévenu.");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    @GetMapping("/dirigeant/vacations/{enseignantId}/etat.pdf")
    public ResponseEntity<byte[]> etatPdf(@PathVariable Long enseignantId, @RequestParam(required = false) String mois) {
        YearMonth m = mois(mois);
        var etat = vacations.etat(enseignantId, m);
        return DirigeantScolariteController.pdf(pdf.etatVacations(etat, vacations.lignes(enseignantId, m), m),
                "vacations-" + etat.enseignant().getNom() + "-" + m);
    }

    // ── Enseignant ───────────────────────────────────────────────────────────────────────────

    @GetMapping("/enseignant/vacations")
    public String mesVacations(@RequestParam(required = false) String mois, Model model, Principal principal) {
        Enseignant e = enseignantRepository.findByEmail(principal.getName()).orElse(null);
        YearMonth m = mois(mois);
        model.addAttribute("enseignant", e);
        model.addAttribute("mois", m);
        model.addAttribute("libelleMois", VacationService.libelleMois(m));
        model.addAttribute("etat", e != null ? vacations.etat(e.getId(), m) : null);
        model.addAttribute("lignes", e != null ? vacations.lignes(e.getId(), m) : java.util.List.of());
        model.addAttribute("moisConnus", e != null ? vacations.moisDe(e.getId()) : java.util.List.of());
        return "enseignant/vacations";
    }

    @GetMapping("/enseignant/vacations/etat.pdf")
    public ResponseEntity<byte[]> monEtat(@RequestParam(required = false) String mois, Principal principal) {
        Enseignant e = enseignantRepository.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        YearMonth m = mois(mois);
        return DirigeantScolariteController.pdf(pdf.etatVacations(vacations.etat(e.getId(), m), vacations.lignes(e.getId(), m), m), "mes-vacations-" + m);
    }
}
