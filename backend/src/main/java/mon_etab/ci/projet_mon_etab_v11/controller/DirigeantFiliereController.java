package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Filiere;
import mon_etab.ci.projet_mon_etab_v11.repository.FiliereRepository;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

/** Espace dirigeant : filières (ou séries) proposées par l'établissement. */
@Controller
@RequestMapping("/dirigeant/filieres")
@RequiredArgsConstructor
public class DirigeantFiliereController {

    private final FiliereRepository filiereRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public String liste(Model model) {
        var filieres = filiereRepository.findAllByOrderByNomAsc();
        filieres.forEach(f -> f.getClasses().size()); // charge les classes pour l'affichage
        model.addAttribute("filieres", filieres);
        return "dirigeant/filieres";
    }

    @GetMapping("/nouvelle")
    public String nouvelle(Model model) {
        model.addAttribute("filiere", new Filiere());
        return "dirigeant/filiere-form";
    }

    @GetMapping("/{id}/modifier")
    @Transactional(readOnly = true)
    public String modifier(@PathVariable Long id, Model model) {
        var filiere = filiereRepository.findById(id).orElse(null);
        if (filiere == null) {
            return Redirections.message("/dirigeant/filieres", "error", "Filière introuvable.");
        }
        filiere.getClasses().size();
        model.addAttribute("filiere", filiere);
        return "dirigeant/filiere-form";
    }

    @PostMapping({"/sauvegarder", "/{id}/modifier"})
    public String enregistrer(@PathVariable(required = false) Long id, @ModelAttribute Filiere saisie) {
        if (!StringUtils.hasText(saisie.getNom())) {
            return Redirections.message(id == null ? "/dirigeant/filieres/nouvelle" : "/dirigeant/filieres/" + id + "/modifier",
                    "error", "Le nom de la filière est obligatoire.");
        }
        Filiere filiere = id == null ? new Filiere() : filiereRepository.findById(id).orElseGet(Filiere::new);
        filiere.setNom(saisie.getNom().trim());
        filiere.setCode(vide(saisie.getCode()) ? null : saisie.getCode().trim().toUpperCase());
        filiere.setDepartement(vide(saisie.getDepartement()) ? null : saisie.getDepartement().trim());
        filiere.setCycle(vide(saisie.getCycle()) ? null : saisie.getCycle().trim());
        filiere.setDureeAnnees(saisie.getDureeAnnees());
        filiere.setDescription(vide(saisie.getDescription()) ? null : saisie.getDescription().trim());
        filiereRepository.save(filiere);
        return Redirections.message("/dirigeant/filieres", "success",
                id == null ? "Filière créée." : "Filière enregistrée.");
    }

    @PostMapping("/{id}/supprimer")
    @Transactional
    public String supprimer(@PathVariable Long id) {
        var filiere = filiereRepository.findById(id).orElse(null);
        if (filiere == null) {
            return Redirections.message("/dirigeant/filieres", "error", "Filière introuvable.");
        }
        if (!filiere.getClasses().isEmpty()) {
            return Redirections.message("/dirigeant/filieres", "error",
                    "Impossible de supprimer « " + filiere.getNom() + " » : " + filiere.getClasses().size()
                            + " classe(s) y sont rattachées. Déplacez-les ou supprimez-les d'abord.");
        }
        filiereRepository.delete(filiere);
        return Redirections.message("/dirigeant/filieres", "success", "Filière supprimée.");
    }

    private static boolean vide(String s) {
        return !StringUtils.hasText(s);
    }
}
