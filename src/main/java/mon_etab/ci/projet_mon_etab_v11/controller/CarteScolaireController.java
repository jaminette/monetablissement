package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.CarteScolaireService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ParentService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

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

    private String afficher(Model model, String espace, String actif, List<CarteScolaireService.Carte> cartes,
                            String titre, String retour) {
        model.addAttribute("espace", espace);
        model.addAttribute("actif", actif);
        model.addAttribute("cartes", cartes);
        model.addAttribute("entete", carteService.entete());
        model.addAttribute("titre", titre);
        model.addAttribute("retour", retour);
        return "carte/cartes";
    }
}
