package mon_etab.ci.projet_mon_etab_v11.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.DoubleAuthService;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Après le mot de passe : demande du code si la double authentification est active, et blocage des pages tant qu'il manque. */
public final class DoubleAuthConfig {

    private DoubleAuthConfig() {
    }

    /** Pages accessibles pendant l'attente du code. */
    private static final List<String> LIBRES = List.of("/verification", "/web-api/session", "/app", "/logout", "/css/", "/js/", "/images/", "/favicon.ico", "/error", "/webjars/");

    public static AuthenticationSuccessHandler apresMotDePasse(UtilisateurRepository utilisateurs, DoubleAuthService doubleAuth, JournalService journal) {
        return (HttpServletRequest req, HttpServletResponse rep, Authentication auth) -> {
            var u = utilisateurs.findByEmail(auth.getName()).orElse(null);
            if (u != null && DoubleAuthService.concerne(u) && u.isDoubleAuthActive()) {
                doubleAuth.envoyer(u, req.getSession(), DoubleAuthService.CONNEXION);
                journal.noterPour(u.getEmail(), DomaineJournal.CONNEXION, "Code de vérification envoyé", null);
                rep.sendRedirect(req.getContextPath() + "/verification");
                return;
            }
            rep.sendRedirect(req.getContextPath() + "/");
        };
    }

    public static OncePerRequestFilter filtre() {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse rep, FilterChain chaine) throws ServletException, IOException {
                HttpSession session = req.getSession(false);
                if (session != null && session.getAttribute(DoubleAuthService.CONNEXION) != null) {
                    String chemin = req.getRequestURI().substring(req.getContextPath().length());
                    if (LIBRES.stream().noneMatch(chemin::startsWith)) {
                        rep.sendRedirect(req.getContextPath() + "/verification");
                        return;
                    }
                }
                chaine.doFilter(req, rep);
            }
        };
    }
}
