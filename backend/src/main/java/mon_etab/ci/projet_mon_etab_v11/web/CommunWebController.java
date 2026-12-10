package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.EspaceService;
import mon_etab.ci.projet_mon_etab_v11.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Notifications (cloche) et pastilles du menu, pour tous les rôles. */
@RestController
@RequestMapping("/web-api")
@RequiredArgsConstructor
public class CommunWebController {

    private final NotificationService notifications;
    private final UtilisateurRepository utilisateurs;
    private final EspaceService espaces;

    public record Notif(Long id, String titre, String texte, String type, String typeLibelle, String icone, boolean lue, boolean aTraiter,
                        LocalDateTime creeLe, String quand) {}

    public record Panneau(long nonLues, long aTraiter, List<Notif> notifications) {}

    private Long moi(Authentication auth) {
        return utilisateurs.findByEmail(auth.getName()).map(u -> u.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @GetMapping("/notifications")
    public Panneau panneau(Authentication auth) {
        Long id = moi(auth);
        var liste = notifications.trenteJours(id).stream().map(n -> new Notif(n.getId(), n.getTitre(), n.getTexte(),
                n.getType() == null ? "INFO" : n.getType().name(), n.getType() == null ? "Information" : n.getType().getLibelle(),
                n.getType() == null ? "fa-circle-info" : n.getType().getIcone(), n.isLue(),
                !n.isLue() && n.getType() != null && n.getType().isATraiter(), n.getCreeLe(), notifications.quand(n.getCreeLe()))).toList();
        return new Panneau(notifications.nonLues(id), liste.stream().filter(Notif::aTraiter).count(), liste);
    }

    /** Marque lue et renvoie le lien à ouvrir. */
    @PostMapping("/notifications/{id}/ouvrir")
    public Map<String, String> ouvrir(@PathVariable Long id, Authentication auth) {
        String lien = notifications.ouvrir(id, moi(auth));
        return Map.of("lien", lien != null && lien.startsWith("/") && !lien.startsWith("//") ? lien : "/notifications");
    }

    @PostMapping("/notifications/lire-tout")
    public Map<String, Boolean> toutLire(Authentication auth) {
        notifications.toutLire(moi(auth));
        return Map.of("ok", true);
    }

    @GetMapping("/badges")
    public Map<String, Long> badges(Authentication auth) {
        return espaces.badges(auth);
    }
}
