package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;

/** Actions sur son propre compte, communes à tous les rôles. */
@Slf4j
@Controller
@RequestMapping("/compte")
@RequiredArgsConstructor
public class CompteController {

    static final int LONGUEUR_MIN = 8;

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    @PostMapping("/mot-de-passe")
    @Transactional
    public String changerMotDePasse(@RequestParam String actuel,
                                    @RequestParam String nouveau,
                                    @RequestParam String confirmation,
                                    Principal principal) {
        Utilisateur u = utilisateurRepository.findByEmail(principal.getName()).orElse(null);
        if (u == null) {
            return "redirect:/login";
        }
        String profil = "/" + espace(u) + "/profil";

        if (!passwordEncoder.matches(actuel, u.getMotDePasse())) {
            return Redirections.message(profil, "error", "Mot de passe actuel incorrect.");
        }
        if (nouveau.length() < LONGUEUR_MIN) {
            return Redirections.message(profil, "error",
                    "Le nouveau mot de passe doit contenir au moins " + LONGUEUR_MIN + " caractères.");
        }
        if (!nouveau.equals(confirmation)) {
            return Redirections.message(profil, "error", "La confirmation ne correspond pas au nouveau mot de passe.");
        }
        if (passwordEncoder.matches(nouveau, u.getMotDePasse())) {
            return Redirections.message(profil, "error", "Le nouveau mot de passe doit être différent de l'actuel.");
        }
        u.setMotDePasse(passwordEncoder.encode(nouveau));
        utilisateurRepository.save(u);
        log.info("Mot de passe modifié pour {}", u.getEmail());
        return Redirections.message(profil, "success", "Mot de passe modifié.");
    }

    private static String espace(Utilisateur u) {
        if (u.getRole() == null) {
            return "eleve";
        }
        return switch (u.getRole()) {
            case ADMIN, STAFF -> "dirigeant";
            case TEACHER -> "enseignant";
            case PARENT -> "parent";
            case STUDENT -> "eleve";
            case SUPER_ADMIN -> "plateforme";
        };
    }
}
