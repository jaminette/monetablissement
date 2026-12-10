package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/dirigeant/banque/alertes")
@RequiredArgsConstructor
public class DirigeantAlertController {

    private final AlertRepository alertRepository;
    private final mon_etab.ci.projet_mon_etab_v11.service.ScolariteService scolariteService;

    // Charge les alertes en attente et réutilise la page dirigeant/banque
    @GetMapping
    public String listerAlertes(Model model) {
        model.addAttribute("alertsPending", alertRepository.findByStatus(AlertStatus.PENDING));
        return "dirigeant/banque";
    }

    @PostMapping("/{id}/confirmer")
    public String confirmer(@PathVariable Long id, RedirectAttributes ra) {
        var alert = alertRepository.findById(id).orElse(null);
        if (alert == null) {
            ra.addFlashAttribute("error", "Alerte introuvable");
            return "redirect:/dirigeant/banque/alertes";
        }
        alert.setStatus(AlertStatus.CONFIRMED);
        alertRepository.save(alert);
        // Le paiement confirmé devient un encaissement de scolarité (avec reçu)
        try {
            scolariteService.enregistrerPaiementEnLigne(alert);
        } catch (RuntimeException ignore) {
            // pas d'année ou d'élève : la confirmation reste valable
        }
        ra.addFlashAttribute("success", "Paiement confirmé pour l'alerte #" + id);
        return "redirect:/dirigeant/banque/alertes";
    }

    @PostMapping("/{id}/rejeter")
    public String rejeter(@PathVariable Long id, RedirectAttributes ra) {
        var alert = alertRepository.findById(id).orElse(null);
        if (alert == null) {
            ra.addFlashAttribute("error", "Alerte introuvable");
            return "redirect:/dirigeant/banque/alertes";
        }
        alert.setStatus(AlertStatus.REJECTED);
        alertRepository.save(alert);
        ra.addFlashAttribute("success", "Paiement rejeté pour l'alerte #" + id);
        return "redirect:/dirigeant/banque/alertes";
    }
}
