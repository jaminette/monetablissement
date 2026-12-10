package mon_etab.ci.projet_mon_etab_v11.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.MotDePasseOublieService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Pages publiques « mot de passe oublié » et « nouveau mot de passe ». */
@Controller
@RequiredArgsConstructor
public class MotDePasseOublieController {

    private final MotDePasseOublieService service;

    /** Adresse publique du site pour le lien envoyé (sinon déduite de la requête). */
    @Value("${app.url-publique:}")
    private String urlPublique;

    @GetMapping("/mot-de-passe-oublie")
    public String formulaire() {
        return "auth/mot-de-passe-oublie";
    }

    @PostMapping("/mot-de-passe-oublie")
    public String demander(@RequestParam String email, HttpServletRequest req, Model model) {
        service.demander(email, urlSite(req));
        model.addAttribute("envoye", true);
        return "auth/mot-de-passe-oublie";
    }

    @GetMapping("/reinitialiser")
    public String nouveau(@RequestParam(required = false) String jeton, Model model) {
        model.addAttribute("jeton", jeton);
        model.addAttribute("valide", service.verifier(jeton).isPresent());
        model.addAttribute("longueur", MotDePasseOublieService.LONGUEUR_MIN);
        return "auth/reinitialiser";
    }

    @PostMapping("/reinitialiser")
    public String enregistrer(@RequestParam String jeton, @RequestParam String nouveau, @RequestParam String confirmation, Model model) {
        try {
            service.reinitialiser(jeton, nouveau, confirmation);
            return "redirect:/login?reinitialise";
        } catch (RuntimeException e) {
            model.addAttribute("jeton", jeton);
            model.addAttribute("valide", service.verifier(jeton).isPresent());
            model.addAttribute("longueur", MotDePasseOublieService.LONGUEUR_MIN);
            model.addAttribute("erreur", e.getMessage());
            return "auth/reinitialiser";
        }
    }

    private String urlSite(HttpServletRequest req) {
        if (urlPublique != null && !urlPublique.isBlank()) {
            return urlPublique.replaceAll("/+$", "");
        }
        String port = (req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort();
        return req.getScheme() + "://" + req.getServerName() + port + req.getContextPath();
    }
}
