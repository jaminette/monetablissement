package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

/** Centre de notifications, commun à tous les espaces. */
@Controller
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notifications;
    private final UtilisateurRepository utilisateurRepository;

    @GetMapping
    public String index(Model model, Principal principal) {
        Utilisateur u = moi(principal);
        model.addAttribute("notifications", notifications.recentes(u.getId(), 100));
        model.addAttribute("espace", espace(u.getRole()));
        return "notifications";
    }

    /** Contenu du panneau de la cloche (chargé à l'ouverture). */
    @GetMapping("/panneau")
    public String panneau(Model model, Principal principal) {
        Utilisateur u = moi(principal);
        var liste = notifications.trenteJours(u.getId());
        model.addAttribute("notifications", liste);
        model.addAttribute("nonLues", notifications.nonLues(u.getId()));
        model.addAttribute("aTraiter", liste.stream().filter(n -> !n.isLue() && n.getType() != null && n.getType().isATraiter()).count());
        return "fragments/notifications :: panneau";
    }

    @GetMapping("/{id:\\d+}")
    public String ouvrir(@PathVariable Long id, Principal principal) {
        String lien = notifications.ouvrir(id, moi(principal).getId());
        // Lien interne uniquement
        return "redirect:" + (lien != null && lien.startsWith("/") && !lien.startsWith("//") ? lien : "/notifications");
    }

    @PostMapping("/lire-tout")
    public String toutLire(Principal principal,
                           @org.springframework.web.bind.annotation.RequestHeader(value = "X-Requested-With", required = false) String ajax) {
        notifications.toutLire(moi(principal).getId());
        // Depuis le panneau : pas de redirection, la page reste ouverte
        return "fetch".equals(ajax) ? "fragments/notifications :: vide" : "redirect:/notifications";
    }

    private Utilisateur moi(Principal principal) {
        return utilisateurRepository.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    static String espace(UserRole role) {
        if (role == null) return "eleve";
        return switch (role.name()) {
            case "ADMIN", "STAFF" -> "dirigeant";
            case "TEACHER" -> "enseignant";
            case "PARENT" -> "parent";
            default -> "eleve";
        };
    }
}
