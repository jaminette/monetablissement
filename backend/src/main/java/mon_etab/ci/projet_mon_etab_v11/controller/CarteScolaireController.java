package mon_etab.ci.projet_mon_etab_v11.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Anciennes adresses des cartes scolaires : les pages sont désormais dans l'application Angular
 * (voir web/CartesWebController pour les données). Les liens existants restent valables.
 */
@Controller
public class CarteScolaireController {

    @GetMapping("/dirigeant/eleves/{id}/carte")
    public String carteEleve(@PathVariable Long id) {
        return "redirect:/app/direction/eleves/" + id + "/carte";
    }

    @GetMapping("/dirigeant/classes/{id}/cartes")
    public String cartesClasse(@PathVariable Long id) {
        return "redirect:/app/direction/classes/" + id + "/cartes";
    }

    @GetMapping("/eleve/carte")
    public String maCarte() {
        return "redirect:/app/eleve/carte";
    }

    @GetMapping("/parent/cartes")
    public String cartesEnfants() {
        return "redirect:/app/parent/cartes";
    }
}
