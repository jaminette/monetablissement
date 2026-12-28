package mon_etab.ci.projet_mon_etab_v11.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.Etablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.ParametresEtablissement;
import mon_etab.ci.projet_mon_etab_v11.repository.EtablissementRepository;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;

/**
 * Vitrine publique de chaque établissement : {@code /e/<code>}. L'établissement ouvert est retenu dans la session
 * du visiteur : la page de connexion et le mot de passe oublié portent alors son nom et son logo.
 */
@Controller
@RequiredArgsConstructor
public class VitrineEtablissementController {

    private final EtablissementRepository etablissements;
    private final ExecutionEtablissement execution;
    private final ParametresService parametres;

    /** Identité publique d'un établissement (page de connexion). */
    public record Identite(String code, String nom, String sigle, String ville, String logo, String accroche, boolean suspendu) {}

    @GetMapping("/e/{code}")
    public String vitrine(@PathVariable String code, HttpServletRequest req, Model model) {
        Etablissement e = choisir(code, req);
        ParametresEtablissement p = execution.executer(e.getId(), () -> parametres.get());
        VitrineController.Coordonnees c = execution.executer(e.getId(), () -> VitrineController.coordonnees(parametres));
        model.addAttribute("etab", c);
        model.addAttribute("nomAffiche", c.nom() != null ? c.nom() : e.getNom());
        model.addAttribute("code", e.getCode());
        model.addAttribute("suspendu", !e.isActif());
        model.addAttribute("logo", PhotoService.url(p.getLogoPath()));
        model.addAttribute("accroche", StringUtils.hasText(p.getAccroche()) ? p.getAccroche().strip() : null);
        model.addAttribute("paragraphes", paragraphes(p.getPresentation()));
        model.addAttribute("type", p.getTypeEtablissement() == null ? null : p.getTypeEtablissement().getLibelle());
        model.addAttribute("annee", java.time.Year.now().getValue());
        return "vitrine-etablissement";
    }

    /** Lien « Se connecter » d'une vitrine : retient l'établissement puis ouvre la connexion. */
    @GetMapping("/e/{code}/connexion")
    public String connexion(@PathVariable String code, HttpServletRequest req) {
        choisir(code, req);
        return "redirect:/app/connexion";
    }

    /** Page de connexion ouverte avec ?etab=<code> : retient l'établissement et renvoie son identité. */
    @GetMapping("/web-api/session/etablissement")
    @ResponseBody
    public Identite identite(@RequestParam(required = false) String code, HttpServletRequest req) {
        Etablissement e;
        if (StringUtils.hasText(code)) {
            e = choisir(code, req);
        } else {
            Long id = EtablissementCourant.actuel();
            if (!EtablissementCourant.reel(id)) {
                return null;
            }
            e = execution.enPlateforme(() -> etablissements.findById(id).orElse(null));
            if (e == null) {
                return null;
            }
        }
        ParametresEtablissement p = execution.executer(e.getId(), () -> parametres.get());
        return new Identite(e.getCode(), StringUtils.hasText(p.getNom()) ? p.getNom() : e.getNom(), p.getSigle(), p.getVille(),
                PhotoService.url(p.getLogoPath()), p.getAccroche(), !e.isActif());
    }

    private Etablissement choisir(String code, HttpServletRequest req) {
        String c = code == null ? "" : code.trim().toLowerCase(java.util.Locale.ROOT);
        Etablissement e = c.matches("[a-z0-9]+(-[a-z0-9]+)*")
                ? execution.enPlateforme(() -> etablissements.findByCode(c).orElse(null)) : null;
        if (e == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Établissement introuvable");
        }
        req.getSession(true).setAttribute(EtablissementCourant.CHOIX_VISITEUR, e.getId());
        return e;
    }

    static List<String> paragraphes(String texte) {
        if (!StringUtils.hasText(texte)) {
            return List.of();
        }
        return Arrays.stream(texte.strip().split("\\R\\s*\\R")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }
}
