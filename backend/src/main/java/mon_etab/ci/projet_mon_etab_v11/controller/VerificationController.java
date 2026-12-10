package mon_etab.ci.projet_mon_etab_v11.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.DoubleAuthService;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** Saisie du code à la connexion, et activation / désactivation depuis le profil. */
@Controller
@RequiredArgsConstructor
public class VerificationController {

    private final DoubleAuthService doubleAuth;
    private final UtilisateurRepository utilisateurs;
    private final JournalService journal;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    // ── Connexion ────────────────────────────────────────────────────────────────────────────

    @GetMapping("/verification")
    public String page(HttpSession session, Model model) {
        var c = (DoubleAuthService.Code) session.getAttribute(DoubleAuthService.CONNEXION);
        if (c == null) {
            return "redirect:/";
        }
        model.addAttribute("code", c);
        return "auth/verification";
    }

    @PostMapping("/verification")
    public String verifier(@RequestParam String code, HttpServletRequest req, Principal principal, Model model) {
        HttpSession session = req.getSession();
        var r = doubleAuth.verifier(session, DoubleAuthService.CONNEXION, code);
        String qui = principal != null ? principal.getName() : null;
        switch (r) {
            case OK -> {
                req.changeSessionId();
                journal.noterPour(qui, DomaineJournal.CONNEXION, "Double authentification réussie", null);
                return "redirect:/";
            }
            case FAUX -> {
                journal.noterPour(qui, DomaineJournal.CONNEXION, "Code de vérification incorrect", null);
                model.addAttribute("code", session.getAttribute(DoubleAuthService.CONNEXION));
                model.addAttribute("erreur", "Code incorrect.");
                return "auth/verification";
            }
            default -> {
                journal.noterPour(qui, DomaineJournal.CONNEXION, "Double authentification échouée", "code expiré ou trop d'essais");
                SecurityContextHolder.clearContext();
                session.invalidate();
                return "redirect:/login?expire";
            }
        }
    }

    @PostMapping("/verification/renvoyer")
    public String renvoyer(HttpSession session, Principal principal) {
        if (session.getAttribute(DoubleAuthService.CONNEXION) == null) {
            return "redirect:/";
        }
        if (doubleAuth.renvoiPossible(session, DoubleAuthService.CONNEXION)) {
            utilisateurs.findByEmail(principal.getName()).ifPresent(u -> doubleAuth.envoyer(u, session, DoubleAuthService.CONNEXION));
            return "redirect:/verification?renvoye";
        }
        return "redirect:/verification?attendre";
    }

    // ── Profil : activation et désactivation ─────────────────────────────────────────────────

    private Utilisateur moi(Principal principal) {
        Utilisateur u = utilisateurs.findByEmail(principal.getName()).orElseThrow();
        if (!DoubleAuthService.concerne(u)) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        }
        return u;
    }

    @PostMapping("/compte/double-auth/activer")
    public String activer(HttpSession session, Principal principal) {
        Utilisateur u = moi(principal);
        doubleAuth.envoyer(u, session, DoubleAuthService.ACTIVATION);
        return Redirections.message("/dirigeant/profil", "success", "Un code vient d'être envoyé : saisissez-le pour terminer l'activation.");
    }

    @PostMapping("/compte/double-auth/confirmer")
    @Transactional
    public String confirmer(@RequestParam String code, HttpSession session, Principal principal) {
        Utilisateur u = moi(principal);
        var r = doubleAuth.verifier(session, DoubleAuthService.ACTIVATION, code);
        if (r == DoubleAuthService.Resultat.OK) {
            u.setDoubleAuth(true);
            utilisateurs.save(u);
            return Redirections.message("/dirigeant/profil", "success", "Double authentification activée : un code vous sera demandé à chaque connexion.");
        }
        if (r == DoubleAuthService.Resultat.EXPIRE) {
            session.removeAttribute(DoubleAuthService.ACTIVATION);
            return Redirections.message("/dirigeant/profil", "error", "Code expiré ou trop d'essais : recommencez l'activation.");
        }
        return Redirections.message("/dirigeant/profil", "error", "Code incorrect.");
    }

    @PostMapping("/compte/double-auth/desactiver")
    @Transactional
    public String desactiver(@RequestParam String motDePasse, Principal principal) {
        Utilisateur u = moi(principal);
        if (!passwordEncoder.matches(motDePasse, u.getMotDePasse())) {
            return Redirections.message("/dirigeant/profil", "error", "Mot de passe incorrect : la double authentification reste active.");
        }
        u.setDoubleAuth(false);
        utilisateurs.save(u);
        return Redirections.message("/dirigeant/profil", "success", "Double authentification désactivée.");
    }

    @PostMapping("/compte/double-auth/annuler")
    public String annuler(HttpSession session) {
        session.removeAttribute(DoubleAuthService.ACTIVATION);
        return "redirect:/dirigeant/profil";
    }
}
