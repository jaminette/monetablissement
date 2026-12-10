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

/** Espace dirigeant : gestion des élèves. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantEleveController {

    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.service.PhotoService photoService;


    private final DirigeantService dirigeantService;
    private final EleveService eleveService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final mon_etab.ci.projet_mon_etab_v11.service.AnneeScolaireService anneeScolaireService;

    @GetMapping("/eleves")
    public String eleves(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("eleves", eleveService.getAllEleves());
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des élèves: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("eleves", List.of());
        }
        
        return "dirigeant/eleves";
    }

    // === GESTION CRUD ELEVES ===
    
    @GetMapping("/eleves/nouveau")
    public String nouveauEleve(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("parents", parentService.getAllParents());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du formulaire: " + e.getMessage());
        }
        
        return "dirigeant/eleve-form";
    }
    
    @PostMapping("/eleves/sauvegarder")
    public String sauvegarderEleve(@RequestParam String nom, 
                                   @RequestParam String prenom,
                                   @RequestParam String email,
                                   @RequestParam String motDePasse,
                                   @RequestParam(required = false) Long classeId,
                                   @RequestParam(required = false) Long parentId,
                                   @RequestParam(required = false) MultipartFile photo,
                                   @RequestParam String typeParent,
                                   @RequestParam(required = false) String parentPrenom,
                                   @RequestParam(required = false) String parentNom,
                                   @RequestParam(required = false) String parentEmail,
                                   @RequestParam(required = false) String parentMotDePasse,
                                   @RequestParam(required = false, name = "parentSexe") String parentSexe,
                                   @RequestParam(required = false, name = "parentTelephone") String parentTelephone,
                                   @RequestParam(required = false, name = "parentAdresse") String parentAdresse,
                                   @RequestParam(required = false, name = "parentVille") String parentVille,
                                   @RequestParam(required = false, name = "parentPays") String parentPays,
                                   @RequestParam(required = false, name = "parentDateNaissance") String parentDateNaissanceStr,
                                   @RequestParam(required = false) String parentLieuNaissance,
                                   @RequestParam(required = false) String parentProfession,
                                   @RequestParam(required = false, name = "parentTypeDocumentIdentite") String parentTypeDocumentIdentite,
                                   @RequestParam(required = false, name = "parentNumeroDocumentIdentite") String parentNumeroDocumentIdentite,
                                   @RequestParam(required = false, name = "parentCompteBancaireId") String parentCompteBancaireId,
                                   @RequestParam(required = false, name = "parentCompteBancaireActif") String parentCompteBancaireActifStr,
                                   @RequestParam(required = false, name = "parentDateCreationCompteBancaire") String parentDateCreationCompteBancaireStr,
                                   // Champs élève (hérités)
                                   @RequestParam(required = false) String sexe,
                                   @RequestParam(required = false) String telephone,
                                   @RequestParam(required = false) String adresse,
                                   @RequestParam(required = false) String ville,
                                   @RequestParam(required = false) String pays,
                                   @RequestParam(required = false, name = "dateNaissance") String dateNaissanceStr,
                                   @RequestParam(required = false) String lieuNaissance,
                                   @RequestParam(required = false) String profession,
                                   @RequestParam(required = false) String matricule,
                                   @RequestParam(required = false) String nationalite,
                                   @RequestParam(required = false) String eleveCode,
                                   Model model) {
        try {
            // Gérer l'upload de photo
            String photoPath = null;
            if (photo != null && !photo.isEmpty()) {
                photoPath = photoService.enregistrer(photo, "eleves");
            }
            // Parsing des dates/booleans en toute sécurité
            java.time.LocalDate parentDateNaissance = null;
            if (parentDateNaissanceStr != null && !parentDateNaissanceStr.isBlank()) {
                parentDateNaissance = java.time.LocalDate.parse(parentDateNaissanceStr);
            }
            java.lang.Boolean parentCompteBancaireActif = null;
            if (parentCompteBancaireActifStr != null && !parentCompteBancaireActifStr.isBlank()) {
                parentCompteBancaireActif = java.lang.Boolean.parseBoolean(parentCompteBancaireActifStr);
            }
            java.time.LocalDate parentDateCreationCompteBancaire = null;
            if (parentDateCreationCompteBancaireStr != null && !parentDateCreationCompteBancaireStr.isBlank()) {
                parentDateCreationCompteBancaire = java.time.LocalDate.parse(parentDateCreationCompteBancaireStr);
            }
            java.time.LocalDate dateNaissance = null;
            if (dateNaissanceStr != null && !dateNaissanceStr.isBlank()) {
                dateNaissance = java.time.LocalDate.parse(dateNaissanceStr);
            }
            
            // Normaliser les sexes (élève et parent) pour respecter la contrainte BD (M/F)
            String sexeEleveNormalise = sexe;
            if (sexeEleveNormalise != null) {
                if ("HOMME".equalsIgnoreCase(sexeEleveNormalise) || "MASCULIN".equalsIgnoreCase(sexeEleveNormalise)) {
                    sexeEleveNormalise = "M";
                } else if ("FEMME".equalsIgnoreCase(sexeEleveNormalise) || "FEMININ".equalsIgnoreCase(sexeEleveNormalise) || "FÉMININ".equalsIgnoreCase(sexeEleveNormalise)) {
                    sexeEleveNormalise = "F";
                }
            }
            String sexeParentNormalise = parentSexe;
            if (sexeParentNormalise != null) {
                if ("HOMME".equalsIgnoreCase(sexeParentNormalise) || "MASCULIN".equalsIgnoreCase(sexeParentNormalise)) {
                    sexeParentNormalise = "M";
                } else if ("FEMME".equalsIgnoreCase(sexeParentNormalise) || "FEMININ".equalsIgnoreCase(sexeParentNormalise) || "FÉMININ".equalsIgnoreCase(sexeParentNormalise)) {
                    sexeParentNormalise = "F";
                }
            }
            // Gérer la création ou sélection du parent
            Long finalParentId = null;
            
            if ("nouveau".equals(typeParent)) {
                // Créer un nouveau parent avec tous les champs disponibles
                if (parentPrenom != null && parentNom != null && parentEmail != null && parentMotDePasse != null) {
                    var parentDTO = ParentDTO.builder()
                            .prenom(parentPrenom)
                            .nom(parentNom)
                            .email(parentEmail)
                            .sexe(sexeParentNormalise)
                            .telephone(parentTelephone)
                            .adresse(parentAdresse)
                            .ville(parentVille)
                            .pays(parentPays)
                            .dateNaissance(parentDateNaissance)
                            .lieuNaissance(parentLieuNaissance)
                            .profession(parentProfession)
                            .typeDocumentIdentite(parentTypeDocumentIdentite)
                            .numeroDocumentIdentite(parentNumeroDocumentIdentite)
                            .compteBancaireId(parentCompteBancaireId)
                            .compteBancaireActif(parentCompteBancaireActif)
                            .dateCreationCompteBancaire(parentDateCreationCompteBancaire)
                            .build();
                    
                    var parentCree = parentService.addParentComplet(parentDTO, parentMotDePasse);
                    finalParentId = parentCree.getId();
                }
            } else if ("existant".equals(typeParent)) {
                // Utiliser un parent existant
                finalParentId = parentId;
            }
            
            // Créer le DTO élève
            EleveDTO eleveDTO = EleveDTO.builder()
                    .nom(nom)
                    .prenom(prenom)
                    .email(email)
                    .photoPath(photoPath)
                    .sexe(sexeEleveNormalise)
                    .telephone(telephone)
                    .adresse(adresse)
                    .ville(ville)
                    .pays(pays)
                    .dateNaissance(dateNaissance)
                    .lieuNaissance(lieuNaissance)
                    .profession(profession)
                    .matricule(matricule)
                    .nationalite(nationalite)
                    .eleveCode(eleveCode)
                    .build();
                    
            // Si une classe est sélectionnée
            if (classeId != null) {
                var classe = classeService.getClasseById(classeId);
                eleveDTO.setClasse(classe);
            }
            
            // Sauvegarder l'élève complet avec mot de passe et parent
            eleveService.addEleveComplet(eleveDTO, motDePasse, finalParentId);
            
            String message = "Élève créé avec succès";
            if ("nouveau".equals(typeParent) && finalParentId != null) {
                message += " (parent créé également)";
            }
            
            return Redirections.message("/dirigeant/eleves", "success", "" + message);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la création: " + e.getMessage());
            // Recharger les données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("parents", parentService.getAllParents());
            return "dirigeant/eleve-form";
        }
    }
    
    @GetMapping("/eleves/{id}/modifier")
    public String modifierEleve(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var eleve = eleveService.getEleveById(id);
            model.addAttribute("eleve", eleve);
            model.addAttribute("parcours", anneeScolaireService.parcours(id));
            
            // Données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("parents", parentService.getAllParents());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'élève: " + e.getMessage());
            return "redirect:/dirigeant/eleves";
        }
        
        return "dirigeant/eleve-form";
    }
    
    @GetMapping("/eleves/{id}/details")
    public String detailsEleve(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var eleve = eleveService.getEleveById(id);
            model.addAttribute("eleve", eleve);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'élève: " + e.getMessage());
            return "redirect:/dirigeant/eleves";
        }
        
        return "dirigeant/eleve-details";
    }
    
    @PostMapping("/eleves/{id}/supprimer")
    public String supprimerEleve(@PathVariable Long id) {
        try {
            eleveService.deleteEleve(id);
            return Redirections.message("/dirigeant/eleves", "success", "Élève supprimé avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/eleves", "error", "Erreur lors de la suppression: " + e.getMessage());
        }
    }

    @PostMapping("/eleves/{id}/modifier")
    public String modifierEleve(@PathVariable Long id,
                                @RequestParam String nom,
                                @RequestParam String prenom,
                                @RequestParam String email,
                                @RequestParam(required = false) Long classeId,
                                @RequestParam(required = false) MultipartFile photo,
                                @RequestParam(required = false) String sexe,
                                @RequestParam(required = false) String telephone,
                                @RequestParam(required = false) String adresse,
                                @RequestParam(required = false) String ville,
                                @RequestParam(required = false) String pays,
                                @RequestParam(required = false) LocalDate dateNaissance,
                                @RequestParam(required = false) String lieuNaissance,
                                @RequestParam(required = false) String profession,
                                @RequestParam(required = false) String matricule,
                                @RequestParam(required = false) String nationalite,
                                @RequestParam(required = false) String eleveCode,
                                Model model) {
        try {
            String photoPath = null;
            if (photo != null && !photo.isEmpty()) {
                photoPath = photoService.enregistrer(photo, "eleves");
            }

            var eleveDTO = eleveService.getEleveById(id);
            eleveDTO.setNom(nom);
            eleveDTO.setPrenom(prenom);
            eleveDTO.setEmail(email);
            if (photoPath != null) eleveDTO.setPhotoPath(photoPath);
            eleveDTO.setSexe(sexe);
            eleveDTO.setTelephone(telephone);
            eleveDTO.setAdresse(adresse);
            eleveDTO.setVille(ville);
            eleveDTO.setPays(pays);
            eleveDTO.setDateNaissance(dateNaissance);
            eleveDTO.setLieuNaissance(lieuNaissance);
            eleveDTO.setProfession(profession);
            eleveDTO.setMatricule(matricule);
            eleveDTO.setNationalite(nationalite);
            eleveDTO.setEleveCode(eleveCode);

            if (classeId != null) {
                var classeDTO = classeService.getClasseById(classeId);
                eleveDTO.setClasse(classeDTO);
            }

            eleveService.updateEleve(id, eleveDTO);
            return Redirections.message("/dirigeant/eleves", "success", "Élève modifié avec succès");
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("parents", parentService.getAllParents());
            return "dirigeant/eleve-form";
        }
    }
}
