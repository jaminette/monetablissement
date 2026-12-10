package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Met l'utilisateur connecté à disposition de toutes les pages ({@code ${moi}}),
 * pour la barre d'application commune (nom, initiales, rôle).
 */
@ControllerAdvice(annotations = Controller.class)
@RequiredArgsConstructor
public class CurrentUserAdvice {

    private final UtilisateurRepository utilisateurRepository;
    private final mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametresService;
    private final mon_etab.ci.projet_mon_etab_v11.service.NotificationService notificationService;
    private final mon_etab.ci.projet_mon_etab_v11.service.EspaceService espaceService;

    /** Nombre de tâches par lien de module (pastilles du menu latéral). */
    @ModelAttribute("badges")
    public java.util.Map<String, Long> badges() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return java.util.Map.of();
        }
        try {
            return espaceService.badges(auth);
        } catch (Exception e) {
            return java.util.Map.of();
        }
    }

    private long nonLues(Long id) {
        try {
            return notificationService.nonLues(id);
        } catch (Exception e) {
            return 0;
        }
    }

    /** Nom de l'établissement affiché dans la barre d'application. */
    @ModelAttribute("nomEtablissement")
    public String nomEtablissement() {
        try {
            return parametresService.nomEtablissement();
        } catch (Exception e) {
            return "Smart Academy";
        }
    }

    /** Vocabulaire adapté au type d'établissement : « Élèves » ou « Étudiants ». */
    @ModelAttribute("libEleve")
    public String libEleve() {
        try {
            return parametresService.libelleEleve();
        } catch (Exception e) {
            return "Élève";
        }
    }

    @ModelAttribute("libEleves")
    public String libEleves() {
        return libEleve() + "s";
    }

    /** Frais d'inscription définis dans les paramètres (pré-remplissage du paiement). */
    @ModelAttribute("fraisInscription")
    public Double fraisInscription() {
        try {
            return parametresService.get().getFraisInscription();
        } catch (Exception e) {
            return null;
        }
    }

    public record UtilisateurConnecte(String nomComplet, String prenom, String email, String initiales, String role, Long id, long nonLues,
                                     boolean admin, java.util.Set<String> droits) {
        /** Accès à un domaine de l'espace Direction (toujours vrai pour le chef d'établissement). */
        public boolean peut(String module) {
            return admin || (droits != null && droits.contains(module));
        }
    }

    @ModelAttribute("moi")
    public UtilisateurConnecte moi() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return utilisateurRepository.findByEmail(auth.getName())
                .map(u -> {
                    String prenom = u.getPrenom() == null ? "" : u.getPrenom().trim();
                    String nom = u.getNom() == null ? "" : u.getNom().trim();
                    String initiales = (prenom.isEmpty() ? "" : prenom.substring(0, 1))
                            + (nom.isEmpty() ? "" : nom.substring(0, 1));
                    String role = u.getRole() == null ? "" : u.getRole().getDisplayName();
                    return new UtilisateurConnecte((prenom + " " + nom).trim(), prenom, u.getEmail(),
                            initiales.isEmpty() ? "?" : initiales.toUpperCase(), role, u.getId(), nonLues(u.getId()),
                            u.getRole() == mon_etab.ci.projet_mon_etab_v11.enums.UserRole.ADMIN,
                            u instanceof mon_etab.ci.projet_mon_etab_v11.entity.Personnel p
                                    ? p.getModules().stream().map(Enum::name).collect(java.util.stream.Collectors.toSet()) : java.util.Set.of());
                })
                .orElse(new UtilisateurConnecte(auth.getName(), auth.getName(), auth.getName(), "?", "", null, 0, false, java.util.Set.of()));
    }
}
