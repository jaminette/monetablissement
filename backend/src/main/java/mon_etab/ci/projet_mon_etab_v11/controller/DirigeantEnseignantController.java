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

/** Espace dirigeant : gestion des enseignants. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantEnseignantController {

    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.service.PhotoService photoService;


    private final DirigeantService dirigeantService;
    private final EnseignantService enseignantService;
    private final ClasseService classeService;
    private final MatiereService matiereService;

    @GetMapping("/enseignants/{id}/details")
    public String detailsEnseignant(@PathVariable Long id, Model model, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantById(id);
            model.addAttribute("enseignant", enseignant);
            return "dirigeant/enseignant-details";
        } catch (Exception e) {
            return Redirections.message("/dirigeant/enseignants", "error", "Enseignant introuvable");
        }
    }

    @GetMapping("/enseignants")
    public String enseignants(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("enseignants", enseignantService.getAllEnseignants());
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des enseignants: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("enseignants", List.of());
        }
        
        return "dirigeant/enseignants";
    }

    // === GESTION CRUD ENSEIGNANTS ===
    
    @GetMapping("/enseignants/nouveau")
    public String nouvelEnseignant(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du formulaire: " + e.getMessage());
        }
        
        return "dirigeant/enseignant-form";
    }
    
    @PostMapping("/enseignants/sauvegarder")
    public String sauvegarderEnseignant(@RequestParam String nom, 
                                        @RequestParam String prenom,
                                        @RequestParam String email,
                                        @RequestParam String motDePasse,
                                        @RequestParam(required = false) String telephone,
                                        @RequestParam(required = false) String sexe,
                                        @RequestParam(required = false) String adresse,
                                        @RequestParam(required = false) String ville,
                                        @RequestParam(required = false) String pays,
                                        @RequestParam(required = false, name = "dateNaissance") String dateNaissanceStr,
                                        @RequestParam(required = false) String lieuNaissance,
                                        @RequestParam(required = false) String profession,
                                        @RequestParam(required = false) String specialite,
                                        @RequestParam(required = false) MultipartFile photo,
                                        @RequestParam(required = false) Integer anneesExperience,
                                        @RequestParam(required = false) Double salaire,
                                        @RequestParam(required = false, name = "dateEmbauche") String dateEmbaucheStr,
                                        @RequestParam(required = false) String numeroMatricule,
                                        @RequestParam(required = false) List<Long> matiereIds,
                                        @RequestParam(required = false) List<Long> classeIds,
                                        @RequestParam(required = false) String typeDocumentIdentite,
                                        @RequestParam(required = false) String numeroDocumentIdentite,
                                        @RequestParam(required = false) String compteBancaireId,
                                        @RequestParam(required = false, name = "compteBancaireActif") String compteBancaireActifStr,
                                        @RequestParam(required = false, name = "dateCreationCompteBancaire") String dateCreationCompteBancaireStr,
                                        Model model) {
        try {
            // Gérer l'upload de photo
            String photoPath = null;
            if (photo != null && !photo.isEmpty()) {
                photoPath = photoService.enregistrer(photo, "enseignants");
            }
            // Parsing sûr des champs optionnels
            LocalDate dateNaissance = null;
            if (dateNaissanceStr != null && !dateNaissanceStr.isBlank()) {
                dateNaissance = LocalDate.parse(dateNaissanceStr);
            }
            Boolean compteBancaireActif = null;
            if (compteBancaireActifStr != null && !compteBancaireActifStr.isBlank()) {
                compteBancaireActif = Boolean.parseBoolean(compteBancaireActifStr);
            }
            LocalDate dateCreationCompteBancaire = null;
            if (dateCreationCompteBancaireStr != null && !dateCreationCompteBancaireStr.isBlank()) {
                dateCreationCompteBancaire = LocalDate.parse(dateCreationCompteBancaireStr);
            }
            // Normaliser le sexe pour respecter la contrainte BD (M/F)
            String sexeNormalise = sexe;
            // Parsing champs RH
            LocalDate dateEmbauche = null;
            if (dateEmbaucheStr != null && !dateEmbaucheStr.isBlank()) {
                dateEmbauche = LocalDate.parse(dateEmbaucheStr);
            }
            if (sexeNormalise != null) {
                if ("HOMME".equalsIgnoreCase(sexeNormalise) || "MASCULIN".equalsIgnoreCase(sexeNormalise)) {
                    sexeNormalise = "M";
                } else if ("FEMME".equalsIgnoreCase(sexeNormalise) || "FEMININ".equalsIgnoreCase(sexeNormalise) || "FÉMININ".equalsIgnoreCase(sexeNormalise)) {
                    sexeNormalise = "F";
                }
            }
            
            // Créer le DTO enseignant
            var enseignantDTO = EnseignantDTO.builder()
                    .nom(nom)
                    .prenom(prenom)
                    .email(email)
                    .telephone(telephone)
                    .sexe(sexeNormalise)
                    .adresse(adresse)
                    .ville(ville)
                    .pays(pays)
                    .dateNaissance(dateNaissance)
                    .lieuNaissance(lieuNaissance)
                    .profession(profession)
                    .specialite(specialite)
                    .anneesExperience(anneesExperience)
                    .salaire(salaire)
                    .dateEmbauche(dateEmbauche)
                    .numeroMatricule(numeroMatricule)
                    .photoPath(photoPath)
                    .typeDocumentIdentite(typeDocumentIdentite)
                    .numeroDocumentIdentite(numeroDocumentIdentite)
                    .compteBancaireId(compteBancaireId)
                    .compteBancaireActif(compteBancaireActif)
                    .dateCreationCompteBancaire(dateCreationCompteBancaire)
                    .build();
                    
            // Sauvegarder l'enseignant complet avec mot de passe et rôle
            enseignantService.addEnseignantComplet(enseignantDTO, motDePasse, classeIds, matiereIds);
            
            return Redirections.message("/dirigeant/enseignants", "success", "Enseignant créé avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la création: " + e.getMessage());
            // Recharger les données nécessaires pour réafficher correctement le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            return "dirigeant/enseignant-form";
        }
    }
    
    @GetMapping("/enseignants/{id}/modifier")
    public String modifierEnseignant(@PathVariable Long id, Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            var enseignant = enseignantService.getEnseignantById(id);
            model.addAttribute("enseignant", enseignant);
            
            // Données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'enseignant: " + e.getMessage());
            return "redirect:/dirigeant/enseignants";
        }
        
        return "dirigeant/enseignant-form";
    }
    
    @PostMapping("/enseignants/{id}/modifier")
    public String modifierEnseignant(@PathVariable Long id,
                                     @RequestParam String nom,
                                     @RequestParam String prenom,
                                     @RequestParam String email,
                                     @RequestParam(required = false) String telephone,
                                     @RequestParam(required = false) String sexe,
                                     @RequestParam(required = false) String adresse,
                                     @RequestParam(required = false) String ville,
                                     @RequestParam(required = false) String pays,
                                     @RequestParam(required = false) LocalDate dateNaissance,
                                     @RequestParam(required = false) String lieuNaissance,
                                     @RequestParam(required = false) String profession,
                                     @RequestParam(required = false) String specialite,
                                     @RequestParam(required = false) MultipartFile photo,
                                     @RequestParam(required = false) Integer anneesExperience,
                                     @RequestParam(required = false) Double salaire,
                                     @RequestParam(required = false) LocalDate dateEmbauche,
                                     @RequestParam(required = false) String numeroMatricule,
                                     @RequestParam(required = false) List<Long> matiereIds,
                                     @RequestParam(required = false) List<Long> classeIds,
                                     @RequestParam(required = false) String typeDocumentIdentite,
                                     @RequestParam(required = false) String numeroDocumentIdentite,
                                     @RequestParam(required = false) String compteBancaireId,
                                     @RequestParam(required = false) Boolean compteBancaireActif,
                                     @RequestParam(required = false) LocalDate dateCreationCompteBancaire,
                                     Model model) {
        try {
            // Gérer l'upload de photo si fournie
            String photoPath = null;
            if (photo != null && !photo.isEmpty()) {
                photoPath = photoService.enregistrer(photo, "enseignants");
            }
            
            // Récupérer l'enseignant existant et le modifier
            var enseignantDTO = enseignantService.getEnseignantById(id);
            enseignantDTO.setNom(nom);
            enseignantDTO.setPrenom(prenom);
            enseignantDTO.setEmail(email);
            enseignantDTO.setTelephone(telephone);
            enseignantDTO.setSexe(sexe);
            enseignantDTO.setAdresse(adresse);
            enseignantDTO.setVille(ville);
            enseignantDTO.setPays(pays);
            enseignantDTO.setDateNaissance(dateNaissance);
            enseignantDTO.setLieuNaissance(lieuNaissance);
            enseignantDTO.setProfession(profession);
            enseignantDTO.setSpecialite(specialite);
            enseignantDTO.setAnneesExperience(anneesExperience);
            enseignantDTO.setSalaire(salaire);
            enseignantDTO.setDateEmbauche(dateEmbauche);
            enseignantDTO.setNumeroMatricule(numeroMatricule);
            
            if (photoPath != null) {
                enseignantDTO.setPhotoPath(photoPath);
            }
            
            // Construire les listes de classes et matières pour le DTO
            if (classeIds != null && !classeIds.isEmpty()) {
                var classes = classeIds.stream()
                    .map(classeId -> ClasseDTO.builder().id(classeId).build())
                    .collect(java.util.stream.Collectors.toList());
                enseignantDTO.setClasses(classes);
            } else {
                enseignantDTO.setClasses(null);
            }
            
            if (matiereIds != null && !matiereIds.isEmpty()) {
                var matieres = matiereIds.stream()
                    .map(matiereId -> MatiereDTO.builder().id(matiereId).build())
                    .collect(java.util.stream.Collectors.toList());
                enseignantDTO.setMatieres(matieres);
            } else {
                enseignantDTO.setMatieres(null);
            }
            
            // Identité / Banque
            enseignantDTO.setTypeDocumentIdentite(typeDocumentIdentite);
            enseignantDTO.setNumeroDocumentIdentite(numeroDocumentIdentite);
            enseignantDTO.setCompteBancaireId(compteBancaireId);
            enseignantDTO.setCompteBancaireActif(compteBancaireActif);
            enseignantDTO.setDateCreationCompteBancaire(dateCreationCompteBancaire);
            
            // Mettre à jour l'enseignant
            enseignantService.updateEnseignant(id, enseignantDTO);
            
            return Redirections.message("/dirigeant/enseignants", "success", "Enseignant modifié avec succès");
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            // Recharger les données nécessaires pour le formulaire
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("matieres", matiereService.getAllMatieres());
            return "dirigeant/enseignant-form";
        }
    }
    
    @PostMapping("/enseignants/{id}/supprimer")
    public String supprimerEnseignant(@PathVariable Long id) {
        try {
            enseignantService.deleteEnseignant(id);
            return Redirections.message("/dirigeant/enseignants", "success", "Enseignant supprimé avec succès");
        } catch (Exception e) {
            return Redirections.message("/dirigeant/enseignants", "error", "Erreur lors de la suppression: " + e.getMessage());
        }
    }
}
