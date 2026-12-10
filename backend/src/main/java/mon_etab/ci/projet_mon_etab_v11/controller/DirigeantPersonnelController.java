package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.FonctionPersonnel;
import mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces;
import mon_etab.ci.projet_mon_etab_v11.service.PersonnelService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

/** Chef d'établissement : comptes du personnel administratif et leurs accès. */
@Controller
@RequestMapping("/dirigeant/personnel")
@RequiredArgsConstructor
public class DirigeantPersonnelController {

    private final PersonnelService personnel;

    @GetMapping
    public String index(Model model) {
        model.addAttribute("personnels", personnel.tous());
        model.addAttribute("fonctions", FonctionPersonnel.values());
        model.addAttribute("modules", ModuleAcces.values());
        return "dirigeant/personnel";
    }

    @PostMapping
    public String creer(@RequestParam String prenom, @RequestParam String nom, @RequestParam String email,
                        @RequestParam(required = false) String telephone, @RequestParam FonctionPersonnel fonction,
                        @RequestParam(name = "modules", required = false) List<ModuleAcces> modules, RedirectAttributes ra) {
        try {
            var c = personnel.creer(prenom, nom, email, telephone, fonction, modules == null ? Set.of() : new HashSet<>(modules));
            // Mot de passe provisoire montré une seule fois (attribut flash, jamais dans l'URL)
            ra.addFlashAttribute("identifiants", new String[]{c.personnel().getPrenom() + " " + c.personnel().getNom(), c.personnel().getEmail(), c.motDePasse()});
            return Redirections.message("/dirigeant/personnel", "success", "Compte créé.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/personnel", "error", e.getMessage());
        }
    }

    @PostMapping("/{id}")
    public String modifier(@PathVariable Long id, @RequestParam FonctionPersonnel fonction,
                           @RequestParam(name = "modules", required = false) List<ModuleAcces> modules,
                           @RequestParam(defaultValue = "false") boolean actif) {
        try {
            personnel.modifier(id, fonction, modules == null ? Set.of() : new HashSet<>(modules), actif);
            return Redirections.message("/dirigeant/personnel", "success", "Accès mis à jour ; ils s'appliquent à la prochaine connexion de la personne.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/personnel", "error", e.getMessage());
        }
    }

    @PostMapping("/{id}/mot-de-passe")
    public String reinitialiser(@PathVariable Long id, RedirectAttributes ra) {
        try {
            String mdp = personnel.reinitialiser(id);
            var p = personnel.tous().stream().filter(x -> x.getId().equals(id)).findFirst().orElseThrow();
            ra.addFlashAttribute("identifiants", new String[]{p.getPrenom() + " " + p.getNom(), p.getEmail(), mdp});
            return Redirections.message("/dirigeant/personnel", "success", "Nouveau mot de passe provisoire créé.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/personnel", "error", e.getMessage());
        }
    }
}
