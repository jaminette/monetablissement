package mon_etab.ci.projet_mon_etab_v11.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Personnel;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * Session de l'application Angular (même cookie de session que les pages Thymeleaf) :
 * état, connexion, code de double authentification, déconnexion.
 */
@RestController
@RequestMapping("/web-api/session")
@RequiredArgsConstructor
public class SessionWebController {

    private final AuthenticationManager authenticationManager;
    private final UtilisateurRepository utilisateurs;
    private final DoubleAuthService doubleAuth;
    private final JournalService journal;
    private final NotificationService notifications;
    private final ParametresService parametres;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant etablissements;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement execution;
    private final SecurityContextRepository contexte = new HttpSessionSecurityContextRepository();

    public record Moi(Long id, String nomComplet, String prenom, String email, String initiales, String role, String roleLibelle,
                      String espace, boolean admin, List<String> droits, long nonLues) {}

    public record Etat(boolean connecte, String etape, String destination, Moi utilisateur, String nomEtablissement, String libEleve,
                       Map<String, String> csrf, boolean plusieursEtablissements) {}

    public record Identifiants(String email, String motDePasse) {}

    public record Code(String code) {}

    @GetMapping
    public Etat etat(HttpServletRequest req) {
        return etat(req, null);
    }

    @PostMapping
    public ResponseEntity<?> connexion(@RequestBody Identifiants id, HttpServletRequest req, HttpServletResponse rep) {
        String email = id.email() == null ? "" : id.email().trim().toLowerCase(Locale.ROOT);
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email, id.motDePasse()));
        } catch (org.springframework.security.authentication.LockedException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message",
                    "L'accès de votre établissement est suspendu. Contactez l'équipe Smart Academy."));
        } catch (AuthenticationException e) {
            // L'échec est journalisé par JournalConnexions (événement publié par le gestionnaire d'authentification)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Adresse e-mail ou mot de passe incorrect."));
        }
        // La session de la requête a été ouverte avant la connexion : la suite se fait dans l'établissement du compte
        return execution.executer(etablissements.deCompte(auth.getName()), () -> ouvrir(auth, req, rep));
    }

    private ResponseEntity<?> ouvrir(Authentication auth, HttpServletRequest req, HttpServletResponse rep) {
        if (req.getSession(false) != null) {
            req.changeSessionId(); // protection contre la fixation de session
        }
        var ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(auth);
        SecurityContextHolder.setContext(ctx);
        contexte.saveContext(ctx, req, rep);
        journal.noterPour(auth.getName(), DomaineJournal.CONNEXION, "Connexion", "application");

        Utilisateur u = utilisateurs.findByEmail(auth.getName()).orElse(null);
        if (u != null && DoubleAuthService.concerne(u) && u.isDoubleAuthActive()) {
            var c = doubleAuth.envoyer(u, req.getSession(), DoubleAuthService.CONNEXION);
            journal.noterPour(u.getEmail(), DomaineJournal.CONNEXION, "Code de vérification envoyé", null);
            return ResponseEntity.ok(etat(req, c.getDestination()));
        }
        return ResponseEntity.ok(etat(req, null));
    }

    @PostMapping("/code")
    public ResponseEntity<?> code(@RequestBody Code code, HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String qui = SecurityContextHolder.getContext().getAuthentication() != null ? SecurityContextHolder.getContext().getAuthentication().getName() : null;
        var r = doubleAuth.verifier(session, DoubleAuthService.CONNEXION, code.code());
        switch (r) {
            case OK -> {
                req.changeSessionId();
                journal.noterPour(qui, DomaineJournal.CONNEXION, "Double authentification réussie", "application");
                return ResponseEntity.ok(etat(req, null));
            }
            case FAUX -> {
                journal.noterPour(qui, DomaineJournal.CONNEXION, "Code de vérification incorrect", null);
                var c = (DoubleAuthService.Code) session.getAttribute(DoubleAuthService.CONNEXION);
                return ResponseEntity.badRequest().body(Map.of("message", "Code incorrect.", "essaisRestants", c == null ? 0 : c.getEssaisRestants()));
            }
            default -> {
                journal.noterPour(qui, DomaineJournal.CONNEXION, "Double authentification échouée", "code expiré ou trop d'essais");
                SecurityContextHolder.clearContext();
                if (session != null) session.invalidate();
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Code expiré ou trop d'essais : reconnectez-vous."));
            }
        }
    }

    @DeleteMapping
    public Etat deconnexion(HttpServletRequest req) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && !(auth instanceof AnonymousAuthenticationToken)) {
            journal.noterPour(auth.getName(), DomaineJournal.CONNEXION, "Déconnexion", "application");
        }
        SecurityContextHolder.clearContext();
        HttpSession s = req.getSession(false);
        if (s != null) s.invalidate();
        return etat(req, null);
    }

    private Etat etat(HttpServletRequest req, String destination) {
        Map<String, String> csrf = new HashMap<>();
        if (req.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken t) {
            csrf.put("entete", t.getHeaderName());
            csrf.put("jeton", t.getToken());
        }
        String nom = parametres.nomEtablissement();
        String libEleve = parametres.libelleEleve();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
            return new Etat(false, null, null, null, nom, libEleve, csrf, etablissements.unique() == null);
        }
        HttpSession s = req.getSession(false);
        var attente = s == null ? null : (DoubleAuthService.Code) s.getAttribute(DoubleAuthService.CONNEXION);
        Utilisateur u = utilisateurs.findByEmail(auth.getName()).orElse(null);
        if (attente != null) {
            return new Etat(true, "CODE", destination != null ? destination : attente.getDestination(), null, nom, libEleve, csrf, etablissements.unique() == null);
        }
        return new Etat(true, null, null, u == null ? null : moi(u), nom, libEleve, csrf, etablissements.unique() == null);
    }

    private Moi moi(Utilisateur u) {
        String prenom = u.getPrenom() == null ? "" : u.getPrenom();
        String nom = u.getNom() == null ? "" : u.getNom();
        String initiales = ((prenom.isEmpty() ? "" : prenom.substring(0, 1)) + (nom.isEmpty() ? "" : nom.substring(0, 1))).toUpperCase(Locale.ROOT);
        List<String> droits = u instanceof Personnel p ? p.getModules().stream().map(Enum::name).sorted().toList() : List.of();
        String espace = switch (u.getRole() == null ? UserRole.STUDENT : u.getRole()) {
            case ADMIN, STAFF -> "direction";
            case TEACHER -> "enseignant";
            case PARENT -> "parent";
            case SUPER_ADMIN -> "plateforme";
            default -> "eleve";
        };
        long nonLues;
        try {
            nonLues = notifications.nonLues(u.getId());
        } catch (RuntimeException e) {
            nonLues = 0;
        }
        return new Moi(u.getId(), (prenom + " " + nom).trim(), prenom, u.getEmail(), initiales.isEmpty() ? "?" : initiales,
                u.getRole() == null ? null : u.getRole().name(), u.getRole() == null ? "" : u.getRole().getDisplayName(), espace,
                u.getRole() == UserRole.ADMIN, droits, nonLues);
    }
}
