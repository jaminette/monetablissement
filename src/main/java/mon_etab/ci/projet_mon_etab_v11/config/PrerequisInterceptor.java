package mon_etab.ci.projet_mon_etab_v11.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.PrerequisService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Bloque la création d'éléments dont les prérequis manquent (ex. inscrire un élève sans classe)
 * et renvoie vers l'étape à compléter, avec un message.
 */
@Configuration
@RequiredArgsConstructor
public class PrerequisInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private final PrerequisService prerequis;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns(
                "/dirigeant/filieres/nouvelle", "/dirigeant/filieres/sauvegarder",
                "/dirigeant/classes/nouvelle", "/dirigeant/classes/sauvegarder",
                "/dirigeant/matieres/nouvelle", "/dirigeant/matieres/sauvegarder",
                "/dirigeant/enseignants/nouveau", "/dirigeant/enseignants/sauvegarder",
                "/dirigeant/eleves/nouveau", "/dirigeant/eleves/sauvegarder",
                "/dirigeant/cours/nouveau", "/dirigeant/cours/sauvegarder");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        PrerequisService.Manque manque;
        if (uri.contains("/filieres/") || uri.contains("/matieres/")) {
            manque = prerequis.pourClassesEtMatieres();
        } else if (uri.contains("/classes/")) {
            manque = prerequis.pourClasses();
        } else if (uri.contains("/enseignants/")) {
            manque = prerequis.pourEnseignants();
        } else if (uri.contains("/eleves/")) {
            manque = prerequis.pourEleves();
        } else {
            manque = prerequis.pourCours();
        }
        if (manque == null) {
            return true;
        }
        String cible = manque.lien() + (manque.lien().contains("?") ? "&" : "?") + "error="
                + URLEncoder.encode(manque.message(), StandardCharsets.UTF_8);
        response.sendRedirect(request.getContextPath() + cible);
        return false;
    }
}
