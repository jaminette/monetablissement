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

/** Espace dirigeant : cours et emploi du temps. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantCoursController {

    private final DirigeantService dirigeantService;
    private final EnseignantService enseignantService;
    private final ClasseService classeService;
    private final MatiereService matiereService;
    private final CoursService coursService;

    @GetMapping("/cours")
    public String cours(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Récupérer tous les cours
            model.addAttribute("cours", coursService.getAllCours());
            
            // Données nécessaires pour les filtres et création
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("enseignants", enseignantService.getAllEnseignants());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des cours: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("cours", List.of());
            model.addAttribute("classes", List.of());
            model.addAttribute("matieres", List.of());
            model.addAttribute("enseignants", List.of());
        }
        
        return "dirigeant/cours";
    }

    @GetMapping("/cours/nouveau")
    public String nouveauCours(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("enseignants", enseignantService.getAllEnseignants());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du formulaire: " + e.getMessage());
        }
        
        return "dirigeant/cours-form";
    }

    @PostMapping("/cours/sauvegarder")
    public String sauvegarderCours(@RequestParam Long matiereId,
                                   @RequestParam Long enseignantId,
                                   @RequestParam Long classeId,
                                   @RequestParam String salle,
                                   @RequestParam String jour,
                                   @RequestParam String heureDebut,
                                   @RequestParam int dureeEnMinutes,
                                   Model model) {
        try {
            // Créer le DTO cours
            var coursDTO = CoursDTO.builder()
                    .matiere(MatiereDTO.builder().id(matiereId).build())
                    .enseignant(EnseignantDTO.builder().id(enseignantId).build())
                    .classe(ClasseDTO.builder().id(classeId).build())
                    .salle(salle)
                    .jour(DayOfWeek.valueOf(jour))
                    .heureDebut(LocalTime.parse(heureDebut))
                    .dureeEnMinutes(dureeEnMinutes)
                    .build();
            
            coursService.addCours(coursDTO);
            
            return Redirections.message("/dirigeant/cours", "success", "Cours créé avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la création: " + e.getMessage());
            // Recharger les données pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("enseignants", enseignantService.getAllEnseignants());
            return "dirigeant/cours-form";
        }
    }

    @GetMapping("/cours/{id}/modifier")
    public String modifierCours(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var cours = coursService.getCoursById(id);
            model.addAttribute("cours", cours);
            
            // Données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("enseignants", enseignantService.getAllEnseignants());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du cours: " + e.getMessage());
            return "redirect:/dirigeant/cours";
        }
        
        return "dirigeant/cours-form";
    }

    @PostMapping("/cours/{id}/modifier")
    public String modifierCours(@PathVariable Long id,
                                @RequestParam Long matiereId,
                                @RequestParam Long enseignantId,
                                @RequestParam Long classeId,
                                @RequestParam String salle,
                                @RequestParam String jour,
                                @RequestParam String heureDebut,
                                @RequestParam int dureeEnMinutes,
                                Model model) {
        try {
            // Créer le DTO cours avec les nouvelles données
            var coursDTO = CoursDTO.builder()
                    .matiere(MatiereDTO.builder().id(matiereId).build())
                    .enseignant(EnseignantDTO.builder().id(enseignantId).build())
                    .classe(ClasseDTO.builder().id(classeId).build())
                    .salle(salle)
                    .jour(DayOfWeek.valueOf(jour))
                    .heureDebut(LocalTime.parse(heureDebut))
                    .dureeEnMinutes(dureeEnMinutes)
                    .build();
            
            coursService.updateCours(id, coursDTO);
            
            return Redirections.message("/dirigeant/cours", "success", "Cours modifié avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            // Recharger les données pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("enseignants", enseignantService.getAllEnseignants());
            return "dirigeant/cours-form";
        }
    }

    @PostMapping("/cours/{id}/supprimer")
    public String supprimerCours(@PathVariable Long id) {
        try {
            coursService.deleteCours(id);
            return Redirections.message("/dirigeant/cours", "success", "Cours supprimé avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/cours", "error", "Erreur lors de la suppression: " + e.getMessage());
        }
    }

    @GetMapping("/cours/emploi-du-temps")
    public String emploiDuTemps(Model model, Principal principal, 
                                @RequestParam(required = false) Long classeId) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Récupérer toutes les classes pour le filtre
            var classes = classeService.getAllClasses();
            model.addAttribute("classes", classes);
            
            // Si une classe est sélectionnée, filtrer les cours
            if (classeId != null) {
                var cours = coursService.getCoursByClasse(classeId);
                model.addAttribute("cours", cours);
                model.addAttribute("classeSelectionnee", classeService.getClasseById(classeId));
            } else {
                // Sinon récupérer tous les cours
                model.addAttribute("cours", coursService.getAllCours());
            }
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'emploi du temps: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("classes", List.of());
            model.addAttribute("cours", List.of());
        }
        
        return "dirigeant/emploi-du-temps";
    }

    @PostMapping("/cours/verifier-conflits")
    @ResponseBody
    public Map<String, Object> verifierConflitsHoraires(@RequestParam Long enseignantId,
                                                        @RequestParam Long classeId,
                                                        @RequestParam(required = false) String salle,
                                                        @RequestParam String jour,
                                                        @RequestParam String heureDebut,
                                                        @RequestParam int dureeEnMinutes,
                                                        @RequestParam(required = false) Long coursId) {
        Map<String, Object> response = new HashMap<>();
        
        try {
            DayOfWeek dayOfWeek = DayOfWeek.valueOf(jour);
            LocalTime localTime = LocalTime.parse(heureDebut);
            
            List<CoursDTO> conflitsEnseignant = coursService.detecterConflitsEnseignant(enseignantId, dayOfWeek, localTime, dureeEnMinutes, coursId);
            List<CoursDTO> conflitsClasse = coursService.detecterConflitsClasse(classeId, dayOfWeek, localTime, dureeEnMinutes, coursId);
            List<CoursDTO> conflitsSalle = new ArrayList<>();
            
            if (salle != null && !salle.trim().isEmpty()) {
                conflitsSalle = coursService.detecterConflitsSalle(salle, dayOfWeek, localTime, dureeEnMinutes, coursId);
            }
            
            response.put("success", true);
            response.put("hasConflicts", !conflitsEnseignant.isEmpty() || !conflitsClasse.isEmpty() || !conflitsSalle.isEmpty());
            response.put("conflitsEnseignant", conflitsEnseignant);
            response.put("conflitsClasse", conflitsClasse);
            response.put("conflitsSalle", conflitsSalle);
            
        } catch (Exception e) {
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        
        return response;
    }

    @GetMapping("/cours/enseignants")
    @ResponseBody
    public List<EnseignantDTO> getEnseignantsByMatiereAndClasse(@RequestParam Long matiereId, @RequestParam Long classeId) {
        return enseignantService.getEnseignantsByMatiereAndClasse(matiereId, classeId);
    }
}
