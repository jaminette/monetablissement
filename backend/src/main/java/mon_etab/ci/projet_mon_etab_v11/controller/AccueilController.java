package mon_etab.ci.projet_mon_etab_v11.controller;

import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.List;

/** « / » : page vitrine pour un visiteur ; une personne connectée va directement dans son espace. */
@Controller
public class AccueilController {

    private final ParametresService parametres;

    public AccueilController(ParametresService parametres) {
        this.parametres = parametres;
    }

    @GetMapping("/")
    public String accueil(Authentication auth, Model model) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) {
            return VitrineController.vitrine(model, parametres);
        }
        return "redirect:" + espace(auth);
    }

    /** Première page de l'espace de la personne connectée. */
    static String espace(Authentication auth) {
        var droits = auth.getAuthorities().stream().map(a -> a.getAuthority()).toList();
        if (droits.contains("ROLE_SUPER_ADMIN")) return "/app/plateforme"; // back-office des établissements
        if (droits.contains("ROLE_ADMIN")) return "/app/direction"; // espace Direction en Angular
        if (droits.contains("ROLE_TEACHER")) return "/app/enseignant"; // espace Enseignant en Angular
        if (droits.contains("ROLE_PARENT")) return "/app/parent"; // espace Parent en Angular
        if (droits.contains("ROLE_STAFF")) {
            // Personnel administratif : son premier domaine ouvert, sinon son profil
            for (ModuleAcces m : ModuleAcces.values()) {
                if (droits.contains(m.autorite())) return m.getAccueil();
            }
            return "/dirigeant/profil";
        }
        return "/app/eleve"; // espace Élève en Angular
    }

    /** Bandeau « cours en cours / prochain cours » (tableaux de bord enseignant et élève). */
    public record Hero(String etat, String titre, String detail, Long coursId, boolean enCours) {}

    /** Cours en cours, sinon prochain cours de la journée ; null s'il n'y en a plus. */
    public static Hero hero(List<CoursDTO> duJour, boolean pourEnseignant) {
        java.time.LocalTime maintenant = java.time.LocalTime.now();
        for (CoursDTO c : duJour) {
            java.time.LocalTime fin = c.getHeureDebut().plusMinutes(c.getDureeEnMinutes());
            if (maintenant.isBefore(fin)) {
                boolean enCours = !maintenant.isBefore(c.getHeureDebut());
                String etat = enCours ? "En cours · se termine à " + hhmm(fin)
                        : "Prochain cours à " + hhmm(c.getHeureDebut());
                String titre = (c.getMatiere() != null ? c.getMatiere().getNom() : "Cours")
                        + (pourEnseignant && c.getClasse() != null ? " · " + c.getClasse().getNom() : "");
                List<String> det = new ArrayList<>();
                det.add(hhmm(c.getHeureDebut()) + "–" + hhmm(fin));
                if (c.getSalle() != null && !c.getSalle().isBlank()) det.add("Salle " + c.getSalle());
                if (!pourEnseignant && c.getEnseignant() != null) det.add(c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom());
                return new Hero(etat, titre, String.join(" · ", det), c.getId(), enCours);
            }
        }
        return null;
    }

    private static String hhmm(java.time.LocalTime t) {
        return t.toString().substring(0, 5);
    }
}
