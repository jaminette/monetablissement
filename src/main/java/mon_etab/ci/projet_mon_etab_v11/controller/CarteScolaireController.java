package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.CarteScolaireService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ParentService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.Authentication;

import java.security.Principal;
import java.util.List;
import java.util.Objects;

/**
 * Cartes scolaires imprimables : la direction imprime une carte ou celles d'une classe,
 * l'élève voit la sienne, le parent celles de ses enfants uniquement.
 */
@Controller
@RequiredArgsConstructor
public class CarteScolaireController {

    private final CarteScolaireService carteService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final mon_etab.ci.projet_mon_etab_v11.service.PhotoService photoService;

    @GetMapping("/dirigeant/eleves/{id}/carte")
    public String carteEleve(@PathVariable Long id, Model model) {
        var carte = carteService.carte(id);
        if (carte == null) {
            return Redirections.message("/dirigeant/eleves", "error", "Fiche introuvable.");
        }
        return afficher(model, "dirigeant", "eleves", List.of(carte), carte.prenom() + " " + carte.nom(), "/dirigeant/eleves");
    }

    @GetMapping("/dirigeant/classes/{id}/cartes")
    public String cartesClasse(@PathVariable Long id, Model model) {
        var cartes = carteService.cartesDeLaClasse(id);
        String nom;
        try {
            nom = classeService.getClasseById(id).getNom();
        } catch (Exception e) {
            return Redirections.message("/dirigeant/classes", "error", "Classe introuvable.");
        }
        return afficher(model, "dirigeant", "classes", cartes, "Classe " + nom, "/dirigeant/classes");
    }

    @GetMapping("/eleve/carte")
    public String maCarte(Principal principal, Model model) {
        Long id = carteService.idParEmail(principal.getName());
        var carte = id == null ? null : carteService.carte(id);
        return afficher(model, "eleve", "carte", carte == null ? List.of() : List.of(carte), "Ma carte", "/eleve/dashboard");
    }

    @GetMapping("/parent/cartes")
    public String cartesEnfants(Principal principal, Model model) {
        var parent = parentService.getParentByEmail(principal.getName());
        var cartes = parent == null || parent.getEnfants() == null ? List.<CarteScolaireService.Carte>of()
                : parent.getEnfants().stream().map(e -> carteService.carte(e.getId())).filter(Objects::nonNull).toList();
        return afficher(model, "parent", "cartes", cartes, "Cartes de mes enfants", "/parent/enfants");
    }

    /**
     * Changement de photo depuis la carte : la direction pour tout inscrit, le parent pour ses enfants,
     * l'inscrit pour lui-même. La photo est validée (JPG, PNG, WebP, 5 Mo) par PhotoService.
     */
    @PostMapping("/carte/{id}/photo")
    public String changerPhoto(@PathVariable Long id, @RequestParam("photo") MultipartFile photo,
                               @RequestParam(defaultValue = "/") String retour, Authentication auth) {
        String role = auth.getAuthorities().stream().map(a -> a.getAuthority()).filter(a -> a.startsWith("ROLE_")).findFirst().orElse("");
        boolean autorise = switch (role) {
            case "ROLE_ADMIN" -> true;
            case "ROLE_STAFF" -> auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("MODULE_ELEVES"));
            case "ROLE_PARENT" -> auth.getName().equalsIgnoreCase(String.valueOf(carteService.emailParent(id)));
            case "ROLE_STUDENT" -> id.equals(carteService.idParEmail(auth.getName()));
            default -> false;
        };
        String page = retour.startsWith("/") && !retour.startsWith("//") ? retour : "/";
        if (!autorise) {
            return Redirections.message(page, "error", "Vous ne pouvez pas modifier cette photo.");
        }
        try {
            String chemin = photoService.enregistrer(photo, "eleves");
            if (chemin == null) {
                return Redirections.message(page, "error", "Choisissez une photo.");
            }
            carteService.changerPhoto(id, chemin);
            return Redirections.message(page, "success", "Photo enregistrée.");
        } catch (IllegalArgumentException e) {
            return Redirections.message(page, "error", e.getMessage());
        }
    }

    private String afficher(Model model, String espace, String actif, List<CarteScolaireService.Carte> cartes,
                            String titre, String retour) {
        model.addAttribute("espace", espace);
        model.addAttribute("actif", actif);
        model.addAttribute("cartes", cartes);
        model.addAttribute("entete", carteService.entete());
        model.addAttribute("titre", titre);
        model.addAttribute("retour", retour);
        model.addAttribute("ici", switch (espace) {
            case "eleve" -> "/eleve/carte";
            case "parent" -> "/parent/cartes";
            default -> cartes.size() == 1 ? "/dirigeant/eleves/" + cartes.get(0).id() + "/carte" : retour;
        });
        return "carte/cartes";
    }
}
