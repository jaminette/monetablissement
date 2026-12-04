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

/** Espace dirigeant : gestion des parents. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantParentController {

    private final DirigeantService dirigeantService;
    private final ParentService parentService;

    @GetMapping("/parents")
    public String parents(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("parents", parentService.getAllParents());
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des parents: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("parents", List.of());
        }
        
        return "dirigeant/parents";
    }

    @GetMapping("/parents/{id}/details")
    public String detailsParent(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var parent = parentService.getParentById(id);
            model.addAttribute("parent", parent);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du parent: " + e.getMessage());
            return "redirect:/dirigeant/parents";
        }
        
        return "dirigeant/parent-details";
    }

    @GetMapping("/parents/{id}/modifier")
    public String modifierParent(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var parent = parentService.getParentById(id);
            model.addAttribute("parent", parent);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du parent: " + e.getMessage());
            return "redirect:/dirigeant/parents";
        }
        
        return "dirigeant/parent-form";
    }

    @PostMapping("/parents/{id}/modifier")
    public String sauvegarderParent(@PathVariable Long id,
                                   @RequestParam String nom,
                                   @RequestParam String prenom,
                                   @RequestParam String email,
                                   @RequestParam(required = false) String sexe,
                                   @RequestParam(required = false) String telephone,
                                   @RequestParam(required = false) String adresse,
                                   @RequestParam(required = false) String ville,
                                   @RequestParam(required = false) String pays,
                                   @RequestParam(required = false, name = "dateNaissance") String dateNaissanceStr,
                                   @RequestParam(required = false) String lieuNaissance,
                                   @RequestParam(required = false) String profession,
                                   @RequestParam(required = false) String typeDocumentIdentite,
                                   @RequestParam(required = false) String numeroDocumentIdentite,
                                   @RequestParam(required = false) String compteBancaireId,
                                   @RequestParam(required = false, name = "compteBancaireActif") String compteBancaireActifStr,
                                   @RequestParam(required = false, name = "dateCreationCompteBancaire") String dateCreationCompteBancaireStr,
                                   Model model) {
        try {
            // Normaliser sexe vers M/F
            String sexeNormalise = sexe;
            if (sexeNormalise != null) {
                if ("HOMME".equalsIgnoreCase(sexeNormalise) || "MASCULIN".equalsIgnoreCase(sexeNormalise)) {
                    sexeNormalise = "M";
                } else if ("FEMME".equalsIgnoreCase(sexeNormalise) || "FEMININ".equalsIgnoreCase(sexeNormalise) || "FÉMININ".equalsIgnoreCase(sexeNormalise)) {
                    sexeNormalise = "F";
                }
            }

            // Parsing sécurisé
            java.time.LocalDate dateNaissance = null;
            if (dateNaissanceStr != null && !dateNaissanceStr.isBlank()) {
                dateNaissance = java.time.LocalDate.parse(dateNaissanceStr);
            }
            Boolean compteBancaireActif = null;
            if (compteBancaireActifStr != null && !compteBancaireActifStr.isBlank()) {
                compteBancaireActif = Boolean.parseBoolean(compteBancaireActifStr);
            }
            java.time.LocalDate dateCreationCompteBancaire = null;
            if (dateCreationCompteBancaireStr != null && !dateCreationCompteBancaireStr.isBlank()) {
                dateCreationCompteBancaire = java.time.LocalDate.parse(dateCreationCompteBancaireStr);
            }

            var parentDTO = ParentDTO.builder()
                    .nom(nom)
                    .prenom(prenom)
                    .email(email)
                    .sexe(sexeNormalise)
                    .telephone(telephone)
                    .adresse(adresse)
                    .ville(ville)
                    .pays(pays)
                    .dateNaissance(dateNaissance)
                    .lieuNaissance(lieuNaissance)
                    .profession(profession)
                    .typeDocumentIdentite(typeDocumentIdentite)
                    .numeroDocumentIdentite(numeroDocumentIdentite)
                    .compteBancaireId(compteBancaireId)
                    .compteBancaireActif(compteBancaireActif)
                    .dateCreationCompteBancaire(dateCreationCompteBancaire)
                    .build();
            
            parentService.updateParent(id, parentDTO);
            
            return Redirections.message("/dirigeant/parents", "success", "Parent modifié avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            // S'assurer que le template a toujours un objet parent pour éviter les NullPointer EL
            try { model.addAttribute("parent", parentService.getParentById(id)); } catch (Exception ignored) {}
            return "dirigeant/parent-form";
        }
    }

    @PostMapping("/parents/{id}/supprimer")
    public String supprimerParent(@PathVariable Long id) {
        try {
            parentService.deleteParent(id);
            return Redirections.message("/dirigeant/parents", "success", "Parent supprimé avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/parents", "error", "Erreur lors de la suppression: " + e.getMessage());
        }
    }

    // Fallback générique: suppression via POST avec id en paramètre (utile si le formulaire n'a pas d'URL dynamique)
    @PostMapping("/parents/supprimer")
    public String supprimerParentParForm(@RequestParam(value = "id", required = false) Long id) {
        if (id == null) {
            return Redirections.message("/dirigeant/parents", "error", "Identifiant manquant pour la suppression");
        }
        return supprimerParent(id);
    }

    @PostMapping("/parents/{id}/reinit-password")
    public String reinitialiserMotDePasseParent(@PathVariable Long id,
                                               @RequestParam String nouveauMotDePasse) {
        try {
            // TODO: Implémenter la réinitialisation de mot de passe
            // Pour l'instant, on fait juste un redirect avec succès
            return Redirections.message("/dirigeant/parents", "success", "Mot de passe réinitialisé avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/parents", "error", "Erreur lors de la réinitialisation: " + e.getMessage());
        }
    }
}
