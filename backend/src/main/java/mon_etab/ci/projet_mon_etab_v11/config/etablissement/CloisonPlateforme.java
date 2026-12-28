package mon_etab.ci.projet_mon_etab_v11.config.etablissement;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Cloison entre la plateforme et les établissements, après l'authentification :
 * <ul>
 *   <li>l'administrateur de la plateforme (SUPER_ADMIN) n'ouvre que le back-office, son compte et les pages
 *       publiques : sa session n'est filtrée sur aucun établissement, il ne doit donc atteindre aucun espace
 *       d'établissement ;</li>
 *   <li>les sauvegardes copient toute la base : dès qu'il y a plus d'un établissement, la direction n'y a plus
 *       accès (elles relèvent alors de la plateforme) ;</li>
 *   <li>un établissement suspendu par la plateforme : ses sessions déjà ouvertes sont fermées (la connexion,
 *       elle, est refusée par CustomUserDetailsService). État relu au plus toutes les 15 secondes.</li>
 * </ul>
 */
public class CloisonPlateforme extends OncePerRequestFilter {

    private static final List<String> OUVERT_A_LA_PLATEFORME = List.of(
            "/web-api/plateforme", "/web-api/session", "/web-api/compte", "/compte", "/verification",
            "/app", "/login", "/logout", "/error", "/e", "/photos/logos", "/css", "/js", "/images", "/videos", "/static", "/favicon.ico",
            "/actuator/health");

    private static final List<String> SAUVEGARDES = List.of("/dirigeant/sauvegardes", "/web-api/direction/sauvegardes");

    private final JdbcTemplate jdbc;

    public CloisonPlateforme(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse rep, FilterChain suite) throws ServletException, IOException {
        String chemin = req.getRequestURI().substring(req.getContextPath().length());
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        boolean plateforme = a != null && a.getAuthorities().stream().anyMatch(x -> "ROLE_SUPER_ADMIN".equals(x.getAuthority()));
        if (plateforme && !chemin.equals("/") && OUVERT_A_LA_PLATEFORME.stream().noneMatch(p -> sous(chemin, p))) {
            rep.sendError(HttpServletResponse.SC_FORBIDDEN, "Réservé aux établissements");
            return;
        }
        if (!plateforme && a != null && a.isAuthenticated() && !(a instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)
                && suspendu(a.getName())) {
            SecurityContextHolder.clearContext();
            var session = req.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            if (sous(chemin, "/web-api") || sous(chemin, "/api")) {
                rep.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Établissement suspendu");
            } else {
                rep.sendRedirect(req.getContextPath() + "/app/connexion?suspendu");
            }
            return;
        }
        if (!plateforme && SAUVEGARDES.stream().anyMatch(p -> sous(chemin, p)) && plusieursEtablissements()) {
            rep.sendError(HttpServletResponse.SC_FORBIDDEN, "Les sauvegardes sont gérées par la plateforme");
            return;
        }
        suite.doFilter(req, rep);
    }

    private static boolean sous(String chemin, String prefixe) {
        return chemin.equals(prefixe) || chemin.startsWith(prefixe + "/");
    }

    private static final long DUREE_MS = 15_000;
    private static final java.util.Map<String, long[]> ETATS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Le compte appartient-il à un établissement suspendu ? (mis en mémoire 15 s par compte) */
    private boolean suspendu(String email) {
        long maintenant = System.currentTimeMillis();
        long[] connu = ETATS.get(email);
        if (connu != null && maintenant - connu[0] < DUREE_MS) {
            return connu[1] == 1;
        }
        List<String> statuts = jdbc.queryForList("select e.statut from utilisateur u join etablissements e on e.id = u.etablissement_id "
                + "where u.email = ?", String.class, email);
        boolean s = statuts.size() == 1 && "SUSPENDU".equals(statuts.get(0));
        if (ETATS.size() > 10_000) {
            ETATS.clear();
        }
        ETATS.put(email, new long[]{maintenant, s ? 1 : 0});
        return s;
    }

    /** À appeler quand la plateforme change l'état d'un établissement : effet immédiat. */
    public static void oublierEtats() {
        ETATS.clear();
    }

    private boolean plusieursEtablissements() {
        Integer n = jdbc.queryForObject("select count(*) from etablissements", Integer.class);
        return n != null && n > 1;
    }
}
