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

/** Espace dirigeant : gestion des classes. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantClasseController {

    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.repository.FiliereRepository filiereRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;

    @ModelAttribute("filieres")
    public List<mon_etab.ci.projet_mon_etab_v11.entity.Filiere> filieres() {
        return filiereRepository.findAllByOrderByNomAsc();
    }

    @ModelAttribute("filieresObligatoires")
    public boolean filieresObligatoires() {
        return parametres.filieresObligatoires();
    }


    private final DirigeantService dirigeantService;
    private final ClasseService classeService;

    @GetMapping("/classes")
    public String classes(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("classes", classeService.getAllClasses());
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des classes: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("classes", List.of());
        }
        
        return "dirigeant/classes";
    }

    // === GESTION CRUD CLASSES ===
    
    @GetMapping("/classes/nouvelle")
    public String nouvelleClasse(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du formulaire: " + e.getMessage());
        }
        
        return "dirigeant/classe-form";
    }
    
    @PostMapping("/classes/sauvegarder")
    public String sauvegarderClasse(@RequestParam String nom,
                                    @RequestParam(required = false) Long filiereId,
                                    @RequestParam(required = false) String niveau,
                                    @RequestParam(required = false) String description,
                                    Model model) {
        try {
            // Créer le DTO classe
            if (parametres.filieresObligatoires() && filiereId == null) {
                throw new IllegalArgumentException("choisissez la filière de la classe");
            }
            var classeDTO = ClasseDTO.builder()
                    .nom(nom)
                    .filiereId(filiereId)
                    .niveau(niveau == null || niveau.isBlank() ? null : niveau.trim())
                    .build();
                    
            classeService.addClasse(classeDTO);
            
            return Redirections.message("/dirigeant/classes", "success", "Classe créée avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la création: " + e.getMessage());
            return "dirigeant/classe-form";
        }
    }
    
    @GetMapping("/classes/{id}/modifier")
    public String modifierClasse(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var classe = classeService.getClasseById(id);
            model.addAttribute("classe", classe);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de la classe: " + e.getMessage());
            return "redirect:/dirigeant/classes";
        }
        
        return "dirigeant/classe-form";
    }
    
    @PostMapping("/classes/{id}/modifier")
    public String modifierClasse(@PathVariable Long id,
                                 @RequestParam String nom,
                                 @RequestParam(required = false) String description,
                                 @RequestParam(required = false) Long filiereId,
                                 @RequestParam(required = false) String niveau,
                                 Model model) {
        try {
            // Récupérer et modifier la classe
            var classeDTO = classeService.getClasseById(id);
            classeDTO.setNom(nom);
            classeDTO.setFiliereId(filiereId);
            classeDTO.setNiveau(niveau == null || niveau.isBlank() ? null : niveau.trim());
            
            classeService.updateClasse(id, classeDTO);
            
            return Redirections.message("/dirigeant/classes", "success", "Classe modifiée avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            return "dirigeant/classe-form";
        }
    }
    
    @PostMapping("/classes/{id}/supprimer")
    public String supprimerClasse(@PathVariable Long id) {
        try {
            classeService.deleteClasse(id);
            return Redirections.message("/dirigeant/classes", "success", "Classe supprimée avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/classes", "error", "Erreur lors de la suppression: " + e.getMessage());
        }
    }
}
