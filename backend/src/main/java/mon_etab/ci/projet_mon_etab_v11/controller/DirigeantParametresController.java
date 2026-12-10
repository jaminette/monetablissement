package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.ParametresEtablissement;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Espace dirigeant : paramètres de l'établissement (identité, année scolaire, banque). */
@Controller
@RequestMapping("/dirigeant/parametres")
@RequiredArgsConstructor
public class DirigeantParametresController {

    private final ParametresService parametresService;
    private final mon_etab.ci.projet_mon_etab_v11.service.BaremeService baremeService;

    @GetMapping
    public String afficher(Model model) {
        model.addAttribute("p", parametresService.get());
        model.addAttribute("types", mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.values());
        model.addAttribute("defautEtablissementId", parametresService.etablissementId());
        model.addAttribute("defautCompteId", parametresService.compteId());
        model.addAttribute("defautNumeroCompte", parametresService.numeroCompte());
        return "dirigeant/parametres";
    }

    @PostMapping
    public String enregistrer(@ModelAttribute ParametresEtablissement saisie) {
        parametresService.enregistrer(saisie);
        baremeService.oublier(); // le barème recommandé suit le type d'établissement
        return Redirections.message("/dirigeant/parametres", "success", "Paramètres enregistrés.");
    }
}
