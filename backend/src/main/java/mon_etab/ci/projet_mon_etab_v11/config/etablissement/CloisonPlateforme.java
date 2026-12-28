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
 *       accès (elles relèvent alors de la plateforme).</li>
 * </ul>
 */
public class CloisonPlateforme extends OncePerRequestFilter {

    private static final List<String> OUVERT_A_LA_PLATEFORME = List.of(
            "/web-api/plateforme", "/web-api/session", "/web-api/compte", "/compte", "/verification",
            "/app", "/login", "/logout", "/error", "/css", "/js", "/images", "/videos", "/static", "/favicon.ico",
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
        if (!plateforme && SAUVEGARDES.stream().anyMatch(p -> sous(chemin, p)) && plusieursEtablissements()) {
            rep.sendError(HttpServletResponse.SC_FORBIDDEN, "Les sauvegardes sont gérées par la plateforme");
            return;
        }
        suite.doFilter(req, rep);
    }

    private static boolean sous(String chemin, String prefixe) {
        return chemin.equals(prefixe) || chemin.startsWith(prefixe + "/");
    }

    private boolean plusieursEtablissements() {
        Integer n = jdbc.queryForObject("select count(*) from etablissements", Integer.class);
        return n != null && n > 1;
    }
}
