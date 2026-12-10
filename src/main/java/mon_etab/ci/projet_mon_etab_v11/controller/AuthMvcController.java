package mon_etab.ci.projet_mon_etab_v11.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AuthMvcController {

    /** Affiche les comptes de démonstration sur la page de connexion (jamais en production). */
    @Value("${app.demo-data.enabled:false}")
    private boolean demoActif;

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("demoActif", demoActif);
        return "auth/login";
    }

    @GetMapping("/tableau-de-bord")
    public String redirectToDashboard(Authentication authentication) {
        if (authentication == null) {
            return "redirect:/login";
        }

        // Rediriger selon le rôle de l'utilisateur
        if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_STUDENT"))) {
            return "redirect:/eleve/dashboard";
        } else if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_TEACHER"))) {
            return "redirect:/enseignant/dashboard";
        } else if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_PARENT"))) {
            return "redirect:/parent/dashboard";
        } else if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
            return "redirect:/dirigeant/dashboard";
        } else if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_STAFF"))) {
            return "redirect:" + AccueilController.espace(authentication);
        }

        // Par défaut, rediriger vers login
        return "redirect:/login";
    }
}