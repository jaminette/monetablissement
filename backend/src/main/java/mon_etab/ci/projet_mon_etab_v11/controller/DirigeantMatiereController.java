package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Espace dirigeant : matières et coefficients. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantMatiereController {

    private final DirigeantService dirigeantService;
    private final ClasseService classeService;
    private final MatiereService matiereService;
    private final MatiereClasseService matiereClasseService;

    
    // === GESTION MATIERES ===
    
    @GetMapping("/matieres")
    public String matieres(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("classes", classeService.getAllClasses());
            // Tous les coefficients en une fois, clé "matiereId-classeId" (1 par défaut à l'affichage)
            Map<String, Double> coefficients = new HashMap<>();
            for (MatiereClasseDTO mc : matiereClasseService.getAllMatiereClasses()) {
                if (mc.getMatiere() != null && mc.getClasse() != null && mc.getCoefficient() != null) {
                    coefficients.put(mc.getMatiere().getId() + "-" + mc.getClasse().getId(), mc.getCoefficient());
                }
            }
            model.addAttribute("coefficients", coefficients);
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des matières: " + e.getMessage());
            model.addAttribute("coefficients", Map.of());
            model.addAttribute("dirigeant", null);
            model.addAttribute("matieres", List.of());
            model.addAttribute("classes", List.of());
        }
        
        return "dirigeant/matieres";
    }

    @GetMapping("/matieres/nouvelle")
    public String nouvelleMatiere(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du formulaire: " + e.getMessage());
        }
        
        return "dirigeant/matiere-form";
    }
    
    @PostMapping("/matieres/sauvegarder")
    public String sauvegarderMatiere(@RequestParam String nom,
                                     @RequestParam(required = false) String description,
                                     Model model) {
        try {
            var matiereDTO = MatiereDTO.builder()
                    .nom(nom)
                    .build();
                    
            matiereService.addMatiere(matiereDTO);
            
            return Redirections.message("/dirigeant/matieres", "success", "Matière créée avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la création: " + e.getMessage());
            return "dirigeant/matiere-form";
        }
    }
    
    @GetMapping("/matieres/{id}/modifier")
    public String modifierMatiere(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var matiere = matiereService.getMatiereById(id);
            model.addAttribute("matiere", matiere);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de la matière: " + e.getMessage());
            return "redirect:/dirigeant/matieres";
        }
        
        return "dirigeant/matiere-form";
    }
    
    @PostMapping("/matieres/{id}/modifier")
    public String modifierMatiere(@PathVariable Long id,
                                  @RequestParam String nom,
                                  @RequestParam(required = false) String description,
                                  Model model) {
        try {
            var matiereDTO = matiereService.getMatiereById(id);
            matiereDTO.setNom(nom);
            
            matiereService.updateMatiere(id, matiereDTO);
            
            return Redirections.message("/dirigeant/matieres", "success", "Matière modifiée avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            return "dirigeant/matiere-form";
        }
    }
    
    @PostMapping("/matieres/{id}/supprimer")
    public String supprimerMatiere(@PathVariable Long id) {
        try {
            matiereService.deleteMatiere(id);
            return Redirections.message("/dirigeant/matieres", "success", "Matière supprimée avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/matieres", "error", "Erreur lors de la suppression: " + e.getMessage());
        }
    }

    @GetMapping("/matieres/{matiereId}/classe/{classeId}/coefficient")
    @ResponseBody
    public Double getCoefficientMatiereClasse(@PathVariable Long matiereId, @PathVariable Long classeId) {
        try {
            return matiereClasseService.getCoefficientMatiereClasse(matiereId, classeId);
        } catch (Exception e) {
            return 1.0;
        }
    }
    
    @PostMapping("/matieres/coefficient")
    @ResponseBody
    public String definirCoefficient(@RequestParam Long matiereId,
                                     @RequestParam Long classeId,
                                     @RequestParam Double coefficient) {
        try {
            matiereClasseService.definirCoefficient(matiereId, classeId, coefficient);
            return "success";
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }
}
