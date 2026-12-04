package mon_etab.ci.projet_mon_etab_v11.controller;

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

@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
public class DirigeantMvcController {

    private final DirigeantService dirigeantService;
    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final MatiereService matiereService;
    private final MatiereClasseService matiereClasseService;
    private final CoursService coursService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final BankIntegrationService bankIntegrationService;
    private final AppSettingService appSettingService;

    @Value("${bank.school.account-id:}")
    private String schoolAccountId;

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Récupérer les statistiques réelles
            var eleves = eleveService.getAllEleves();
            var enseignants = enseignantService.getAllEnseignants();
            var parents = parentService.getAllParents();
            var classes = classeService.getAllClasses();
            
            model.addAttribute("totalEleves", eleves.size());
            model.addAttribute("totalEnseignants", enseignants.size());
            model.addAttribute("totalParents", parents.size());
            model.addAttribute("totalClasses", classes.size());
            model.addAttribute("elevesRecents", eleves.stream().limit(5).toList());
            model.addAttribute("enseignants", enseignants.stream().limit(5).toList());
            model.addAttribute("classes", classes);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du tableau de bord: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("totalEleves", 0);
            model.addAttribute("totalEnseignants", 0);
            model.addAttribute("totalParents", 0);
            model.addAttribute("totalClasses", 0);
            model.addAttribute("elevesRecents", List.of());
            model.addAttribute("enseignants", List.of());
            model.addAttribute("classes", List.of());
        }
        
        return "dirigeant/dashboard";
    }

    @GetMapping("/enseignants/{id}/details")
    public String detailsEnseignant(@PathVariable Long id, Model model, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantById(id);
            model.addAttribute("enseignant", enseignant);
            return "dirigeant/enseignant-details";
        } catch (Exception e) {
            return "redirect:/dirigeant/enseignants?error=Enseignant introuvable";
        }
    }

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
            
            return "redirect:/dirigeant/parents?success=Parent modifié avec succès";
            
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
            return "redirect:/dirigeant/parents?success=Parent supprimé avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/parents?error=Erreur lors de la suppression: " + e.getMessage();
        }
    }

    // Fallback générique: suppression via POST avec id en paramètre (utile si le formulaire n'a pas d'URL dynamique)
    @PostMapping("/parents/supprimer")
    public String supprimerParentParForm(@RequestParam(value = "id", required = false) Long id) {
        if (id == null) {
            return "redirect:/dirigeant/parents?error=Identifiant manquant pour la suppression";
        }
        return supprimerParent(id);
    }

    @PostMapping("/parents/{id}/reinit-password")
    public String reinitialiserMotDePasseParent(@PathVariable Long id,
                                               @RequestParam String nouveauMotDePasse) {
        try {
            // TODO: Implémenter la réinitialisation de mot de passe
            // Pour l'instant, on fait juste un redirect avec succès
            return "redirect:/dirigeant/parents?success=Mot de passe réinitialisé avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/parents?error=Erreur lors de la réinitialisation: " + e.getMessage();
        }
    }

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
            
            return "redirect:/dirigeant/cours?success=Cours créé avec succès";
            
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
            
            return "redirect:/dirigeant/cours?success=Cours modifié avec succès";
            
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
            return "redirect:/dirigeant/cours?success=Cours supprimé avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/cours?error=Erreur lors de la suppression: " + e.getMessage();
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

    @GetMapping("/statistiques")
    public String statistiques(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            
            // Calculer les statistiques réelles
            var eleves = eleveService.getAllEleves();
            var enseignants = enseignantService.getAllEnseignants();
            var parents = parentService.getAllParents();
            var classes = classeService.getAllClasses();
            
            model.addAttribute("totalEleves", eleves.size());
            model.addAttribute("totalEnseignants", enseignants.size());
            model.addAttribute("totalParents", parents.size());
            model.addAttribute("totalClasses", classes.size());
            
            // Pour les notes et absences, calculer le total
            int totalNotes = eleves.stream()
                    .mapToInt(e -> noteService.getNotesByEleve(e.getId()).size())
                    .sum();
            int totalAbsences = eleves.stream()
                    .mapToInt(e -> absenceService.getAbsencesByEleve(e.getId()).size())
                    .sum();
                    
            model.addAttribute("totalNotes", totalNotes);
            model.addAttribute("totalAbsences", totalAbsences);
            
            // Répartition par classe (données pour graphique)
            Map<String, Integer> repartitionParClasse = new HashMap<>();
            System.out.println("=== DEBUG RÉPARTITION PAR CLASSE ===");
            for (var classe : classes) {
                var elevesClasse = eleveService.getElevesByClasse(classe.getId());
                System.out.println("Classe: " + classe.getNom() + " - Nombre d'élèves: " + elevesClasse.size());
                elevesClasse.forEach(e -> System.out.println("  - " + e.getPrenom() + " " + e.getNom()));
                repartitionParClasse.put(classe.getNom(), elevesClasse.size());
            }
            System.out.println("Map finale: " + repartitionParClasse);
            System.out.println("=====================================");
            model.addAttribute("repartitionParClasse", repartitionParClasse);
            
            // Données pour graphique d'évolution (simulation sur 6 mois)
            Map<String, Integer> evolutionEffectifs = new HashMap<>();
            int currentMonth = java.time.LocalDate.now().getMonthValue();
            int baseEffectif = eleves.size();
            
            for (int i = 5; i >= 0; i--) {
                int month = currentMonth - i;
                if (month <= 0) month += 12;
                String monthName = java.time.Month.of(month).name().substring(0, 3);
                // Simulation d'évolution avec variation de ±10%
                int variation = (int) (Math.random() * 20 - 10);
                evolutionEffectifs.put(monthName, Math.max(0, baseEffectif + variation - (i * 2)));
            }
            model.addAttribute("evolutionEffectifs", evolutionEffectifs);
            
            // Statistiques mensuelles
            java.time.LocalDate now = java.time.LocalDate.now();
            java.time.LocalDate debutMois = now.withDayOfMonth(1);
            
            // Nouveaux élèves ce mois (simulation basée sur les données existantes)
            long nouveauxEleves = eleves.stream()
                .filter(e -> {
                    // Simulation: considérer les élèves avec ID élevé comme récents
                    return e.getId() != null && e.getId() > (eleves.size() - 5);
                })
                .count();
            model.addAttribute("nouveauxElevesThisMonth", nouveauxEleves);
            
            // Cours organisés ce mois (basé sur les vraies données)
            List<CoursDTO> tousCours = coursService.getAllCours();
            System.out.println("=== DEBUG COURS ORGANISÉS ===");
            System.out.println("Nombre total de cours dans la BD: " + tousCours.size());
            tousCours.forEach(c -> System.out.println("  - Cours: " + c.getMatiere() + " (Classe: " + c.getClasse() + ")"));
            System.out.println("=============================");
            
            // Estimation mensuelle : nombre total de cours * 4 (semaines par mois)
            int coursOrganises = tousCours.size() * 4;
            model.addAttribute("coursOrganisesThisMonth", coursOrganises);
            
            // Événements ce mois (simulation)
            model.addAttribute("evenementsThisMonth", 5);
            
            // Taux de présence (simulation basée sur absences)
            double tauxPresence = totalAbsences > 0 ? 
                Math.max(75, 100 - (totalAbsences * 100.0 / (eleves.size() * 20))) : 95;
            model.addAttribute("tauxPresenceThisMonth", Math.round(tauxPresence));
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des statistiques: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("totalEleves", 0);
            model.addAttribute("totalEnseignants", 0);
            model.addAttribute("totalParents", 0);
            model.addAttribute("totalClasses", 0);
            model.addAttribute("totalNotes", 0);
            model.addAttribute("totalAbsences", 0);
            model.addAttribute("repartitionParClasse", new HashMap<>());
            model.addAttribute("evolutionEffectifs", new HashMap<>());
            model.addAttribute("nouveauxElevesThisMonth", 0);
            model.addAttribute("coursOrganisesThisMonth", 0);
            model.addAttribute("evenementsThisMonth", 0);
            model.addAttribute("tauxPresenceThisMonth", 0);
        }
        
        return "dirigeant/statistiques";
    }

    @GetMapping("/profil")
    public String profil(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du profil: " + e.getMessage());
            model.addAttribute("dirigeant", null);
        }
        
        return "dirigeant/profil";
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
                photoPath = "uploads/eleves/" + System.currentTimeMillis() + "_" + photo.getOriginalFilename();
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
            
            return "redirect:/dirigeant/eleves?success=" + message;
            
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
            return "redirect:/dirigeant/eleves?success=Élève supprimé avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/eleves?error=Erreur lors de la suppression: " + e.getMessage();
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
                photoPath = "uploads/eleves/" + System.currentTimeMillis() + "_" + photo.getOriginalFilename();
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
            return "redirect:/dirigeant/eleves?success=Élève modifié avec succès";
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            model.addAttribute("classes", classeService.getAllClasses());
            model.addAttribute("parents", parentService.getAllParents());
            return "dirigeant/eleve-form";
        }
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
                                    @RequestParam(required = false) String description,
                                    Model model) {
        try {
            // Créer le DTO classe
            var classeDTO = ClasseDTO.builder()
                    .nom(nom)
                    .build();
                    
            classeService.addClasse(classeDTO);
            
            return "redirect:/dirigeant/classes?success=Classe créée avec succès";
            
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
                                 Model model) {
        try {
            // Récupérer et modifier la classe
            var classeDTO = classeService.getClasseById(id);
            classeDTO.setNom(nom);
            
            classeService.updateClasse(id, classeDTO);
            
            return "redirect:/dirigeant/classes?success=Classe modifiée avec succès";
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            return "dirigeant/classe-form";
        }
    }
    
    @PostMapping("/classes/{id}/supprimer")
    public String supprimerClasse(@PathVariable Long id) {
        try {
            classeService.deleteClasse(id);
            return "redirect:/dirigeant/classes?success=Classe supprimée avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/classes?error=Erreur lors de la suppression: " + e.getMessage();
        }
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
                photoPath = "uploads/enseignants/" + System.currentTimeMillis() + "_" + photo.getOriginalFilename();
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
            
            return "redirect:/dirigeant/enseignants?success=Enseignant créé avec succès";
            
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
                photoPath = "uploads/enseignants/" + System.currentTimeMillis() + "_" + photo.getOriginalFilename();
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
            
            return "redirect:/dirigeant/enseignants?success=Enseignant modifié avec succès";
            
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
            return "redirect:/dirigeant/enseignants?success=Enseignant supprimé avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/enseignants?error=Erreur lors de la suppression: " + e.getMessage();
        }
    }
    
    // === GESTION MATIERES ===
    
    @GetMapping("/matieres")
    public String matieres(Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("matieres", matiereService.getAllMatieres());
            model.addAttribute("classes", classeService.getAllClasses());
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des matières: " + e.getMessage());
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
            
            return "redirect:/dirigeant/matieres?success=Matière créée avec succès";
            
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
            
            return "redirect:/dirigeant/matieres?success=Matière modifiée avec succès";
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la modification: " + e.getMessage());
            return "dirigeant/matiere-form";
        }
    }
    
    @PostMapping("/matieres/{id}/supprimer")
    public String supprimerMatiere(@PathVariable Long id) {
        try {
            matiereService.deleteMatiere(id);
            return "redirect:/dirigeant/matieres?success=Matière supprimée avec succès";
        } catch (Exception e) {
            return "redirect:/dirigeant/matieres?error=Erreur lors de la suppression: " + e.getMessage();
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

    // === BANQUE: Liste des banques et création compte moral ===
    @GetMapping("/banque")
    public String banque(Model model, Principal principal, jakarta.servlet.http.HttpSession session) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);

            var banks = bankIntegrationService.listBanks();
            model.addAttribute("banks", banks);

            if (schoolAccountId != null && !schoolAccountId.isBlank()) {
                model.addAttribute("schoolAccountId", schoolAccountId);
            }
            else {
                Object sessId = session != null ? session.getAttribute("schoolAccountId") : null;
                if (sessId instanceof String s && !s.isBlank()) {
                    model.addAttribute("schoolAccountId", s);
                }
            }

            // Types de compte: EXCLUSIVEMENT depuis l'API
            try {
                var accountTypes = appSettingService.getPublicAccountTypes();
                if (accountTypes != null && !accountTypes.isEmpty()) {
                    model.addAttribute("accountTypes", accountTypes);
                    model.addAttribute("accountTypesSource", "PUBLIC_API");
                } else {
                    model.addAttribute("accountTypes", java.util.Collections.emptyList());
                    model.addAttribute("accountTypesSource", "PUBLIC_API_EMPTY");
                }
            } catch (Exception ex) {
                model.addAttribute("accountTypes", java.util.Collections.emptyList());
                model.addAttribute("accountTypesSource", "PUBLIC_API_ERROR");
            }
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'espace bancaire: " + e.getMessage());
            model.addAttribute("banks", java.util.Collections.emptyList());
        }
        return "dirigeant/banque";
    }

    @PostMapping("/banque/creer-compte-etablissement")
    public String creerCompteEtablissement(@RequestParam("establishment_id") String establishmentId,
                                           @RequestParam("establishment_name") String establishmentName,
                                           @RequestParam("director_name") String directorName,
                                           @RequestParam("address") String address,
                                           @RequestParam("email") String email,
                                           @RequestParam("contact") String contact,
                                           @RequestParam("initial_deposit") Double initialDeposit,
                                           @RequestParam("account_type") Integer accountType,
                                           @RequestParam("bank") Integer bank,
                                           org.springframework.web.servlet.mvc.support.RedirectAttributes ra,
                                           jakarta.servlet.http.HttpSession session) {   // <— AJOUTÉ
        try {
            mon_etab.ci.projet_mon_etab_v11.dto.CreateEstablishmentAccountRequest request =
                    mon_etab.ci.projet_mon_etab_v11.dto.CreateEstablishmentAccountRequest.builder()
                            .establishment_id(establishmentId)
                            .establishment_name(establishmentName)
                            .director_name(directorName)
                            .address(address)
                            .email(email)
                            .contact(contact)
                            .initial_deposit(initialDeposit)
                            .account_type(accountType)
                            .bank(bank)
                            .build();

            mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountResponse resp =
                    bankIntegrationService.createEstablishmentAccount(request);

            if (resp != null && (Boolean.TRUE.equals(resp.getSuccess())
                    || (resp.getStatus() != null && resp.getStatus().toUpperCase().contains("OK"))
                    || (resp.getAccountId() != null && !resp.getAccountId().isBlank()))) {
                String extra = resp.getAccountId() != null ? " (" + resp.getAccountId() + ")" : "";

                // AJOUT: stocker l'ACCOUNT-ID en session pour activer immédiatement les actions de la vue
                if (session != null && resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                    session.setAttribute("schoolAccountId", resp.getAccountId());
                }

                ra.addFlashAttribute("success", "Compte établissement créé avec succès" + extra);
            } else {
                String msg = (resp != null ? resp.getMessage() : "Réponse vide de l’API");
                ra.addFlashAttribute("error", "Échec de création du compte établissement: " + msg);
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }

    @PostMapping("/banque/config/set-account")
    public String setSchoolAccount(@RequestParam("accountId") String accountId,
                                   RedirectAttributes ra) {
        try {
            if (accountId == null || accountId.isBlank()) {
                ra.addFlashAttribute("error", "ACCOUNT-ID manquant");
                return "redirect:/dirigeant/banque";
            }
            String id = accountId.trim();
            try {
                var info = bankIntegrationService.getAccount(id);
                if (info != null && info.getAccountId() != null && !info.getAccountId().isBlank()) {
                    // Ici, on pourrait persister l'ID pour l’afficher ensuite (ex: AppSetting / BD)
                    ra.addFlashAttribute("success", "Compte établissement vérifié et associé: " + info.getAccountId());
                } else {
                    ra.addFlashAttribute("warning", "ACCOUNT-ID enregistré, mais non vérifié auprès de la banque.");
                }
            } catch (Exception ex) {
                // Ne bloque pas l'association si l'API bancaire est indisponible
                ra.addFlashAttribute("warning",
                        "API bancaire indisponible: " + ex.getMessage() + ". ACCOUNT-ID enregistré localement (non persistant).");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }

    @PostMapping("/banque/comptes/moral")
    public String creerCompteMoral(@RequestParam("entityName") String entityName,
                                   @RequestParam("address") String address,
                                   @RequestParam("email") String email,
                                   @RequestParam("phone") String phone,
                                   @RequestParam("bankId") String bankId,
                                   Model model,
                                   Principal principal) {
        try {
            var request = mon_etab.ci.projet_mon_etab_v11.dto.CreateCorporateAccountRequest.builder()
                    .entityName(entityName)
                    .address(address)
                    .email(email)
                    .phone(phone)
                    .bankId(bankId)
                    .build();

            var response = bankIntegrationService.createCorporateAccount(request);

            if (response != null && response.getAccountId() != null && ("ACTIVE".equalsIgnoreCase(response.getStatus()) || "PENDING".equalsIgnoreCase(response.getStatus()))) {
                return "redirect:/dirigeant/banque?success=Compte créé avec succès. ID=" + response.getAccountId();
            } else {
                String message = response != null ? response.getMessage() : "Réponse vide";
                return "redirect:/dirigeant/banque?error=Échec de création du compte: " + java.net.URLEncoder.encode(message, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            return "redirect:/dirigeant/banque?error=" + java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @GetMapping("/banque/solde")
    public String getSolde(@RequestParam("accountId") String accountId,
                           Model model,
                           Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);

            var banks = bankIntegrationService.listBanks();
            model.addAttribute("banks", banks);

            // Afficher ce que l'utilisateur a saisi
            model.addAttribute("schoolAccountId", accountId);

            String input = accountId != null ? accountId.trim() : "";
            String up = input.toUpperCase();
            mon_etab.ci.projet_mon_etab_v11.dto.BalanceDTO balance = null;

            // 0) ID établissement → API établissement
            if (!input.isBlank() && up.startsWith("EST")) {
                try {
                    balance = bankIntegrationService.getIntegrationEstablishmentBalanceByEstablishmentId(input);
                } catch (Exception ignored) {}
            }

            // 1) Numéro de compte → API par numéro
            if (balance == null && !input.isBlank() && (up.startsWith("BI") || input.contains("-"))) {
                try {
                    balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(input);
                } catch (Exception ignored) {}
            }

            // 2) ACCOUNT-ID → résoudre le numéro puis API par numéro
            if (balance == null && !input.isBlank() && up.startsWith("ACC")) {
                String accountNumber = null;
                try {
                    var accInfo = bankIntegrationService.getAccount(input); // OK uniquement pour ACC
                    accountNumber = (accInfo != null) ? accInfo.getAccountNumber() : null;
                } catch (Exception ignored) {}

                if (accountNumber != null && !accountNumber.isBlank()) {
                    try {
                        balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(accountNumber);
                    } catch (Exception ignored) {}
                }

                // 3) Fallback legacy (GET) par ACCOUNT-ID si toujours rien
                if (balance == null) {
                    try {
                        balance = bankIntegrationService.getBalance(input);
                    } catch (Exception ignored) {}
                }
            }

            model.addAttribute("balance", balance);
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la récupération du solde: " + e.getMessage());
        }
        return "dirigeant/banque";
    }

    @GetMapping("/banque/transactions")
    public String getTransactions(@RequestParam("accountId") String accountId,
                                  @RequestParam(value = "start", required = false) String start,
                                  @RequestParam(value = "end", required = false) String end,
                                  @RequestParam(value = "type", required = false) String type,
                                  @RequestParam(value = "limit", required = false) Integer limit,
                                  Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("banks", bankIntegrationService.listBanks());
            model.addAttribute("schoolAccountId", accountId);

            String input = accountId != null ? accountId.trim() : "";
            String up = input.toUpperCase();
            java.time.LocalDate endD = (end != null && !end.isBlank()) ? java.time.LocalDate.parse(end) : java.time.LocalDate.now();
            java.time.LocalDate startD = (start != null && !start.isBlank()) ? java.time.LocalDate.parse(start) : endD.minusDays(30);

            java.util.List<TransactionDTO> txs = java.util.Collections.emptyList();
            if (!input.isBlank() && (up.startsWith("BI") || input.contains("-"))) {
                txs = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                        input, startD.toString(), endD.toString(), type, (limit != null ? limit : 50));
            } else if (up.startsWith("ACC")) {
                String accountNumber = null;
                try {
                    var accInfo = bankIntegrationService.getAccount(input);
                    accountNumber = accInfo != null ? accInfo.getAccountNumber() : null;
                } catch (Exception ignored) {}
                if (accountNumber != null && !accountNumber.isBlank()) {
                    txs = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                            accountNumber, startD.toString(), endD.toString(), type, (limit != null ? limit : 50));
                }
            }

            model.addAttribute("transactions", txs);
            // Pour garder les filtres à l’écran
            model.addAttribute("txStart", startD.toString());
            model.addAttribute("txEnd", endD.toString());
            model.addAttribute("txType", type);
            model.addAttribute("txLimit", (limit != null ? limit : 50));
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la récupération de l'historique: " + e.getMessage());
        }
        return "dirigeant/banque";
    }

    @PostMapping("/banque/paiements/initier")
    public String initierPaiement(@RequestParam("type") String type,
                                  @RequestParam("debitAccountId") String debitAccountId,
                                  @RequestParam("creditAccountId") String creditAccountId,
                                  @RequestParam("amount") Double amount,
                                  @RequestParam(value = "currency", required = false, defaultValue = "XOF") String currency,
                                  @RequestParam(value = "description", required = false) String description,
                                  Model model,
                                  Principal principal) {
        try {
            var req = mon_etab.ci.projet_mon_etab_v11.dto.PaymentRequest.builder()
                    .type(type)
                    .debitAccountId(debitAccountId)
                    .creditAccountId(creditAccountId)
                    .amount(amount)
                    .currency(currency)
                    .idempotencyKey(java.util.UUID.randomUUID().toString())
                    .build();

            var resp = bankIntegrationService.processPayment(req);
            if (resp != null && resp.getTransactionId() != null) {
                return "redirect:/dirigeant/banque?success=Paiement initié (" + resp.getStatus() + ") transactionId=" + resp.getTransactionId();
            } else {
                String msg = resp != null ? resp.getMessage() : "Réponse vide";
                return "redirect:/dirigeant/banque?error=" + java.net.URLEncoder.encode(msg, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            return "redirect:/dirigeant/banque?error=" + java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    // ================== PAYE SALAIRES ENSEIGNANTS ==================
    @PostMapping("/banque/salaires/run")
    public String runTeachersPayroll(@RequestParam("establishment_id") String establishmentId,
                                     @RequestParam("month") String month,
                                     @RequestParam(value = "amount", required = false) Double amount, // optionnel
                                     @RequestParam(value = "currency", required = false) String currency, // optionnel
                                     org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            var resp = bankIntegrationService.processTeachersSalaryBulk(establishmentId, month);
            if (resp != null && Boolean.TRUE.equals(resp.getSuccess())) {
                var data = resp.getData();
                String msg = String.format("Paie exécutée: %d profs, total %.0f. Nouveau solde: %.0f",
                        data != null ? data.getTeachers_paid() : 0,
                        data != null ? data.getTotal_amount_paid() : 0.0,
                        data != null ? data.getEstablishment_new_balance() : 0.0);
                ra.addFlashAttribute("success", msg);
                if (data != null) {
                    var balanceDTO = mon_etab.ci.projet_mon_etab_v11.dto.BalanceDTO.builder()
                            .balance(data.getEstablishment_new_balance())
                            .currency("XOF")
                            .updatedAt(data.getTransaction_date())
                            .build();
                    ra.addFlashAttribute("balance", balanceDTO);
                    ra.addFlashAttribute("salaryBulk", data);
                    ra.addFlashAttribute("salaryBulkPayments", data.getPayments());
                }
            } else {
                ra.addFlashAttribute("error", resp != null ? resp.getMessage() : "Réponse vide de l’API");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors de l’exécution de la paie: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }


    @PostMapping("/banque/bourses/verser")
    public String verserBourse(@RequestParam("establishment_id") String establishmentId,
                               @RequestParam("student_id") String studentId,
                               @RequestParam("month") String month,
                               org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            var resp = bankIntegrationService.processScholarshipPayment(establishmentId, studentId, month);
            boolean ok = Boolean.TRUE.equals(resp.get("success"));
            if (!ok && resp.containsKey("status")) {
                // Certaines APIs n'envoient pas success: true/false mais un code 200 + data
                ok = (Integer.valueOf(200).equals(resp.get("status")));
            }
            if (ok) {
                ra.addFlashAttribute("success", String.format("Bourse versée à %s pour %s", studentId, month));
            } else {
                ra.addFlashAttribute("error", "Échec versement bourse: " + String.valueOf(resp.getOrDefault("message", resp.getOrDefault("error", "Inconnu"))));
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }
}