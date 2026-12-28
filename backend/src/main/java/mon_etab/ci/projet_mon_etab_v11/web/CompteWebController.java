package mon_etab.ci.projet_mon_etab_v11.web;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Personnel;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.DoubleAuthService;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

/** Son propre compte (tous les rôles) : profil, mot de passe, double authentification. */
@RestController
@RequestMapping("/web-api/compte")
@RequiredArgsConstructor
public class CompteWebController {

    static final int LONGUEUR_MIN = 8;

    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder passwordEncoder;
    private final DoubleAuthService doubleAuth;
    private final JournalService journal;

    public record Profil(String prenom, String nom, String email, String role, String fonction, boolean doubleAuthActive,
                         String activationEnCours, boolean emailConfigure) {}
    public record ChangementMotDePasse(String actuel, String nouveau, String confirmation) {}
    public record Code(String code) {}
    public record MotDePasse(String motDePasse) {}

    @GetMapping("/profil")
    public Profil profil(Principal principal, HttpSession session) {
        Utilisateur u = moi(principal);
        var activation = session.getAttribute(DoubleAuthService.ACTIVATION) instanceof DoubleAuthService.Code c ? c.getDestination() : null;
        String role = u.getRole() == null ? "Utilisateur" : switch (u.getRole()) {
            case ADMIN -> "Dirigeant — accès complet";
            case STAFF -> "Personnel administratif";
            case TEACHER -> "Enseignant";
            case PARENT -> "Parent";
            case STUDENT -> "Élève";
            case SUPER_ADMIN -> "Administrateur de la plateforme";
        };
        String fonction = u instanceof Personnel p && p.getFonction() != null ? p.getFonction().getLibelle() : null;
        return new Profil(u.getPrenom(), u.getNom(), u.getEmail(), role, fonction, u.isDoubleAuthActive(), activation, doubleAuth.emailDisponible());
    }

    @PostMapping("/mot-de-passe")
    @Transactional
    public void changerMotDePasse(@RequestBody ChangementMotDePasse s, Principal principal) {
        Utilisateur u = moi(principal);
        if (s.actuel() == null || !passwordEncoder.matches(s.actuel(), u.getMotDePasse())) {
            journal.noter(DomaineJournal.COMPTES, "Changement de mot de passe refusé", "Mot de passe actuel incorrect");
            throw new IllegalArgumentException("Mot de passe actuel incorrect.");
        }
        if (s.nouveau() == null || s.nouveau().length() < LONGUEUR_MIN) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit contenir au moins " + LONGUEUR_MIN + " caractères.");
        }
        if (!s.nouveau().equals(s.confirmation())) {
            throw new IllegalArgumentException("La confirmation ne correspond pas au nouveau mot de passe.");
        }
        if (passwordEncoder.matches(s.nouveau(), u.getMotDePasse())) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit être différent de l'actuel.");
        }
        u.setMotDePasse(passwordEncoder.encode(s.nouveau()));
        utilisateurs.save(u);
        journal.noter(DomaineJournal.COMPTES, "Changement de son mot de passe", u.getEmail());
    }

    @PostMapping("/double-auth/activer")
    public Profil activer(Principal principal, HttpSession session) {
        Utilisateur u = moi(principal);
        if (u.isDoubleAuthActive()) {
            throw new IllegalStateException("La double authentification est déjà active.");
        }
        doubleAuth.envoyer(u, session, DoubleAuthService.ACTIVATION);
        return profil(principal, session);
    }

    @PostMapping("/double-auth/confirmer")
    @Transactional
    public Profil confirmer(@RequestBody Code s, Principal principal, HttpSession session) {
        Utilisateur u = moi(principal);
        var r = doubleAuth.verifier(session, DoubleAuthService.ACTIVATION, s.code() == null ? "" : s.code());
        if (r == DoubleAuthService.Resultat.EXPIRE) {
            session.removeAttribute(DoubleAuthService.ACTIVATION);
            throw new IllegalStateException("Code expiré ou trop d'essais : recommencez l'activation.");
        }
        if (r != DoubleAuthService.Resultat.OK) {
            throw new IllegalArgumentException("Code incorrect.");
        }
        u.setDoubleAuth(true);
        utilisateurs.save(u);
        journal.noter(DomaineJournal.COMPTES, "Double authentification activée", u.getEmail());
        return profil(principal, session);
    }

    @PostMapping("/double-auth/annuler")
    public Profil annuler(Principal principal, HttpSession session) {
        session.removeAttribute(DoubleAuthService.ACTIVATION);
        return profil(principal, session);
    }

    @PostMapping("/double-auth/desactiver")
    @Transactional
    public Profil desactiver(@RequestBody MotDePasse s, Principal principal, HttpSession session) {
        Utilisateur u = moi(principal);
        if (s.motDePasse() == null || !passwordEncoder.matches(s.motDePasse(), u.getMotDePasse())) {
            throw new IllegalArgumentException("Mot de passe incorrect : la double authentification reste active.");
        }
        u.setDoubleAuth(false);
        utilisateurs.save(u);
        journal.noter(DomaineJournal.COMPTES, "Double authentification désactivée", u.getEmail());
        return profil(principal, session);
    }

    private Utilisateur moi(Principal principal) {
        return utilisateurs.findByEmail(principal.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }
}
