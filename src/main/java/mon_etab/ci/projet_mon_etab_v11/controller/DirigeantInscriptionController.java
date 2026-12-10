package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Objects;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/dirigeant/inscriptions")
@RequiredArgsConstructor
public class DirigeantInscriptionController {

    private final AlertRepository alertRepository;
    private final EleveService eleveService;
    private final mon_etab.ci.projet_mon_etab_v11.service.ScolariteService scolariteService;

    @GetMapping
    public String index(@RequestParam(value = "tab", defaultValue = "PENDING") String tab, Model model) {
        // Filtrer uniquement les alertes de type paiement d'inscription
        model.addAttribute("pending", alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.PENDING));
        model.addAttribute("confirmed", alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.CONFIRMED));
        model.addAttribute("rejected", alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.REJECTED));
        model.addAttribute("activeTab", tab);

        // Construire la liste des élèves dont l'inscription est confirmée (payée), sans doublons
        var confirmedAlerts = alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.CONFIRMED);
        var paidStudents = confirmedAlerts.stream()
                .map(a -> a.getStudentId())
                .filter(Objects::nonNull)
                .distinct()
                .map(eleveService::getEleveById)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        model.addAttribute("paidStudents", paidStudents);
        return "dirigeant/inscriptions";
    }

    @PostMapping("/{id}/confirmer")
    public String confirmer(@PathVariable Long id, RedirectAttributes ra) {
        var alert = alertRepository.findById(id).orElse(null);
        if (alert == null) {
            ra.addFlashAttribute("error", "Alerte introuvable");
            return "redirect:/dirigeant/inscriptions";
        }
        alert.setStatus(AlertStatus.CONFIRMED);
        alertRepository.save(alert);
        // Le paiement confirmé devient un encaissement de scolarité (avec reçu)
        try {
            scolariteService.enregistrerPaiementEnLigne(alert);
        } catch (RuntimeException ignore) {
            // pas d'année ou d'élève : la confirmation reste valable
        }
        ra.addFlashAttribute("success", "Inscription confirmée (alerte #" + id + ")");
        return "redirect:/dirigeant/inscriptions?tab=PENDING";
    }

    @PostMapping("/{id}/rejeter")
    public String rejeter(@PathVariable Long id, RedirectAttributes ra) {
        var alert = alertRepository.findById(id).orElse(null);
        if (alert == null) {
            ra.addFlashAttribute("error", "Alerte introuvable");
            return "redirect:/dirigeant/inscriptions";
        }
        alert.setStatus(AlertStatus.REJECTED);
        alertRepository.save(alert);
        ra.addFlashAttribute("success", "Inscription rejetée (alerte #" + id + ")");
        return "redirect:/dirigeant/inscriptions?tab=PENDING";
    }
}
