package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/parent")
@RequiredArgsConstructor
@Slf4j
public class ParentMvcController {

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;


    private final ParentService parentService;
    private final EleveService eleveService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final CoursService coursService;
    private final EnseignantService enseignantService;
    private final RendezVousService rendezVousService;
    private final BankIntegrationService bankIntegrationService;
    private final AlertRepository alertRepository;
    private final mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire calendrier;
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private EvaluationService evaluationService;


    @Value("${bank.parent.account-number:}")
    private String parentAccountNumberOverride;


    @Value("${school.establishment-id:EST-2025-010}")
    private String schoolEstablishmentId;

    @Value("${school.academic-year:2025-2026}")
    private String defaultAcademicYear;

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal, @RequestParam(name = "enfant", required = false) Long enfantChoisi) {
        try {
            // Récupérer le parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);
            // Recharger chaque enfant pour avoir la classe (évite les proxies/DTO incomplets)
            java.util.List<EleveDTO> enfantsComplets = new java.util.ArrayList<>();
            if (parent != null && parent.getEnfants() != null) {
                for (var e : parent.getEnfants()) {
                    var full = eleveService.getEleveById(e.getId());
                    if (full != null) enfantsComplets.add(full);
                }
            }
            model.addAttribute("enfants", enfantsComplets);
            
            // Calculer les statistiques pour tous les enfants
            int totalNotes = 0;
            int totalAbsences = 0;
            int totalRetards = 0;

            for (var enfant : enfantsComplets) {
                totalNotes += noteService.getNotesByEleve(enfant.getId()).size();
                var absences = absenceService.getAbsencesByEleve(enfant.getId());
                totalAbsences += (int) absences.stream()
                        .filter(a -> a.getType() == AbsenceType.ABSENCE)
                        .count();
                totalRetards += (int) absences.stream()
                        .filter(a -> a.getType() == AbsenceType.LATE)
                        .count();            }
            model.addAttribute("totalNotes", totalNotes);
            model.addAttribute("totalAbsences", totalAbsences);
            model.addAttribute("totalRetards", totalRetards);
            suiviEnfant(model, enfantsComplets, enfantChoisi);


        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du tableau de bord: " + e.getMessage());
            model.addAttribute("parent", null);
            model.addAttribute("enfants", java.util.Collections.emptyList());
            model.addAttribute("totalNotes", 0);
            model.addAttribute("totalAbsences", 0);
            model.addAttribute("totalRetards", 0);
        }
        
        return "parent/dashboard";
    }

    /** Suivi détaillé de l'enfant choisi (onglets du tableau de bord). */
    private void suiviEnfant(Model model, List<EleveDTO> enfants, Long enfantChoisi) {
        if (enfants.isEmpty()) {
            return;
        }
        EleveDTO enfant = enfants.stream().filter(e -> e.getId().equals(enfantChoisi)).findFirst().orElse(enfants.get(0));
        model.addAttribute("enfant", enfant);
        LocalDate auj = LocalDate.now();
        Trimestre courant = calendrier.trimestreCourant();
        LocalDate[] periode = calendrier.bornes(courant);
        model.addAttribute("trimestre", calendrier.libelle(courant));

        Double moyenne = null;
        try {
            moyenne = noteService.calculerMoyenneTrimestrielle(enfant.getId(), courant);
        } catch (Exception ignore) {
            // pas encore de note
        }
        model.addAttribute("moyenne", moyenne != null && moyenne > 0 ? moyenne : null);

        List<NoteDTO> notes = new java.util.ArrayList<>(noteService.getNotesByEleve(enfant.getId()));
        notes.sort(Comparator.comparing(NoteDTO::getId, Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
        model.addAttribute("dernieresNotes", notes.stream().limit(5).toList());

        var absences = absenceService.getAbsencesByEleve(enfant.getId());
        var duTrimestre = absences.stream()
                .filter(a -> a.getDate() != null && !a.getDate().isBefore(periode[0]) && !a.getDate().isAfter(periode[1])).toList();
        model.addAttribute("absTrimestre", duTrimestre.stream().filter(a -> a.getType() == AbsenceType.ABSENCE).count());
        model.addAttribute("retardsTrimestre", duTrimestre.stream().filter(a -> a.getType() == AbsenceType.LATE).count());
        model.addAttribute("aJustifier", absences.stream().filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED).count());
        var aujourdhui = absences.stream().filter(a -> auj.equals(a.getDate())).toList();
        model.addAttribute("absentAujourdhui", aujourdhui.stream().anyMatch(a -> a.getType() == AbsenceType.ABSENCE));
        model.addAttribute("retardAujourdhui", aujourdhui.stream().anyMatch(a -> a.getType() == AbsenceType.LATE));

        List<EvaluationDTO> aVenir = List.of();
        try {
            if (enfant.getClasse() != null) {
                aVenir = evaluationService.getEvaluationsAVenirPourClasse(enfant.getClasse().getId());
            }
        } catch (Exception ignore) {
            // facultatif
        }
        model.addAttribute("evaluationsAVenir", aVenir.stream().limit(4).toList());

        // Paiement d'inscription envoyé, en attente de validation par la direction
        try {
            model.addAttribute("paiementEnAttente", alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.PENDING).stream()
                    .filter(a -> enfant.getId().equals(a.getStudentId())).findFirst().orElse(null));
        } catch (Exception ignore) {
            // facultatif
        }
    }

    @GetMapping("/enfants")
    public String enfants(Model model, Principal principal) {
        try {
            // Récupérer le parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);
            // Recharger chaque enfant pour garantir la présence de la classe
            java.util.List<EleveDTO> enfantsComplets = new java.util.ArrayList<>();
            if (parent != null && parent.getEnfants() != null) {
                for (var e : parent.getEnfants()) {
                    var full = eleveService.getEleveById(e.getId());
                    if (full != null) enfantsComplets.add(full);
                }
            }
            model.addAttribute("enfants", enfantsComplets);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des enfants: " + e.getMessage());
            model.addAttribute("parent", null);
            model.addAttribute("enfants", java.util.Collections.emptyList());
        }
        
        return "parent/enfants";
    }

    @GetMapping("/enfant/{id}/notes")
    public String notesEnfant(@PathVariable Long id, Model model, Principal principal) {
        try {
            // Récupérer le parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);
            
            // Récupérer l'enfant spécifique
            var enfant = eleveService.getEleveById(id);
            
            // Vérifier que cet enfant appartient bien à ce parent
            boolean estEnfantDuParent = parent != null && parent.getEnfants() != null &&
                    parent.getEnfants().stream().anyMatch(e -> e.getId().equals(id));
            if (!estEnfantDuParent) {
                model.addAttribute("error", "Accès non autorisé à cet enfant");
                model.addAttribute("enfants", parent != null ? parent.getEnfants() : java.util.Collections.emptyList());
                return "parent/enfants";
            }
            
            model.addAttribute("enfant", enfant);
            
            // Récupérer les notes par trimestre pour cet enfant
            var notesT1 = noteService.getNotesByEleveAndTrimestre(id, Trimestre.TRIMESTRE1);
            var notesT2 = noteService.getNotesByEleveAndTrimestre(id, Trimestre.TRIMESTRE2); 
            var notesT3 = noteService.getNotesByEleveAndTrimestre(id, Trimestre.TRIMESTRE3);
            
            model.addAttribute("notesT1", notesT1);
            model.addAttribute("notesT2", notesT2);
            model.addAttribute("notesT3", notesT3);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des notes: " + e.getMessage());
            model.addAttribute("enfant", null);
            model.addAttribute("parent", null);
            model.addAttribute("notesT1", java.util.Collections.emptyList());
            model.addAttribute("notesT2", java.util.Collections.emptyList());
            model.addAttribute("notesT3", java.util.Collections.emptyList());
        }
        
        model.addAttribute("urlBulletin", "/parent/enfant/" + id + "/bulletin/pdf");
        return "parent/notes-enfant";
    }

    @GetMapping("/enfant/{id}/absences")
    public String absencesEnfant(@PathVariable Long id, Model model, Principal principal) {
        try {
            // Récupérer le parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null) {
                model.addAttribute("error", "Parent non trouvé.");
                return "parent/absences-enfant";
            }
            model.addAttribute("parent", parent);

            // Récupérer l'enfant spécifique
            var enfant = eleveService.getEleveById(id);
            if (enfant == null) {
                model.addAttribute("error", "Enfant non trouvé.");
                return "parent/absences-enfant";
            }
            model.addAttribute("enfant", enfant);

            // Récupérer toutes les absences de cet enfant
            var absences = absenceService.getAbsencesByEleve(id);
            if (absences == null) absences = java.util.Collections.emptyList();

            // Trier par date décroissante
            absences = absences.stream()
                    .sorted(Comparator.comparing(AbsenceDTO::getDate).reversed())
                    .collect(Collectors.toList());
            model.addAttribute("absences", absences);

            // Statistiques
            long totalAbsences = absences.stream()
                    .filter(a -> a.getType() == AbsenceType.ABSENCE)
                    .count();

            long totalRetards = absences.stream()
                    .filter(a -> a.getType() == AbsenceType.LATE)
                    .count();

            long totalJustifiees = absences.stream()
                    .filter(a -> a.getStatut() == AbsenceStatus.JUSTIFIED)
                    .count();

            long totalNonJustifiees = absences.stream()
                    .filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED)
                    .count();

            model.addAttribute("totalAbsences", totalAbsences);
            model.addAttribute("totalRetards", totalRetards);
            model.addAttribute("totalJustifiees", totalJustifiees);
            model.addAttribute("totalNonJustifiees", totalNonJustifiees);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des absences : " + e.getMessage());
            model.addAttribute("enfant", null);
            model.addAttribute("parent", null);
            model.addAttribute("absences", java.util.Collections.emptyList());
            model.addAttribute("totalAbsences", 0);
            model.addAttribute("totalRetards", 0);
            model.addAttribute("totalJustifiees", 0);
            model.addAttribute("totalNonJustifiees", 0);
        }

        return "parent/absences-enfant";
    }


    @GetMapping("/messages")
    public String messages(Model model, Principal principal) {
        try {
            // Récupérer le parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);

            // Fournir la liste des enfants (rechargés) pour permettre les actions rapides
            java.util.List<EleveDTO> enfantsComplets = new java.util.ArrayList<>();
            if (parent != null && parent.getEnfants() != null) {
                for (var e : parent.getEnfants()) {
                    var full = eleveService.getEleveById(e.getId());
                    if (full != null) enfantsComplets.add(full);
                }
            }
            model.addAttribute("enfants", enfantsComplets);
            
            // Fournir la liste des enseignants (fallback initial, la liste sera filtrée côté client après sélection de l'enfant)
            var enseignants = enseignantService.getAllEnseignants();
            model.addAttribute("enseignants", enseignants);
            
            // Pour le moment, pas de système de messages développé
            model.addAttribute("messages", java.util.Collections.emptyList());
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des messages: " + e.getMessage());
            model.addAttribute("parent", null);
            model.addAttribute("messages", java.util.Collections.emptyList());
            model.addAttribute("enfants", java.util.Collections.emptyList());
            model.addAttribute("enseignants", java.util.Collections.emptyList());
        }
        
        return "parent/messages";
    }

    @GetMapping("/enfant/{id}/emploi-du-temps")
    public String emploiDuTempsEnfant(@PathVariable Long id, Model model, Principal principal) {
        try {
            // Récupérer le parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);
            
            // Récupérer l'enfant spécifique
            var enfant = eleveService.getEleveById(id);
            model.addAttribute("enfant", enfant);
            
            // Vérifier que cet enfant appartient bien à ce parent
            boolean estEnfantDuParent = parent.getEnfants().stream()
                    .anyMatch(e -> e.getId().equals(id));
            
            if (!estEnfantDuParent) {
                model.addAttribute("error", "Accès non autorisé à cet enfant");
                return "parent/dashboard";
            }
            
            // Récupérer les cours de la classe de l'enfant
            if (enfant.getClasse() != null) {
                var cours = coursService.getCoursByClasse(enfant.getClasse().getId());
                model.addAttribute("cours", cours);
            } else {
                model.addAttribute("cours", java.util.Collections.emptyList());
            }
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'emploi du temps: " + e.getMessage());
            model.addAttribute("enfant", null);
            model.addAttribute("parent", null);
            model.addAttribute("cours", java.util.Collections.emptyList());
        }
        
        return "parent/emploi-du-temps-enfant";
    }

    @GetMapping("/profil")
    public String profil(Model model, Principal principal) {
        try {
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);
            
            // Statistiques générales
            var enfants = parent.getEnfants();
            model.addAttribute("nombreEnfants", enfants.size());
            
            // Statistiques détaillées par enfant
            int totalNotes = 0;
            int totalAbsences = 0;
            int totalRetards = 0;
            double moyenneGenerale = 0;
            int nombreClasses = 0;
            
            for (var enfant : enfants) {
                // Notes de l'enfant
                var notes = noteService.getNotesByEleve(enfant.getId());
                totalNotes += notes.size();
                
                // Calcul de la moyenne pour cet enfant
                if (!notes.isEmpty()) {
                    double sommeNotes = notes.stream()
                            .mapToDouble(note -> note.getValeur())
                            .sum();
                    moyenneGenerale += sommeNotes / notes.size();
                }
                
                // Absences et retards de l'enfant
                var absences = absenceService.getAbsencesByEleve(enfant.getId());
                totalAbsences += (int) absences.stream()
                        .filter(absence -> absence.getType() == AbsenceType.ABSENCE)
                        .count();
                totalRetards += (int) absences.stream()
                        .filter(absence -> absence.getType() == AbsenceType.LATE)
                        .count();
                
                // Classes différentes
                if (enfant.getClasse() != null) {
                    nombreClasses++;
                }
            }
            
            // Moyenne générale de tous les enfants
            if (enfants.size() > 0) {
                moyenneGenerale = moyenneGenerale / enfants.size();
            }
            
            model.addAttribute("totalNotes", totalNotes);
            model.addAttribute("totalAbsences", totalAbsences);
            model.addAttribute("totalRetards", totalRetards);
            model.addAttribute("moyenneGenerale", Math.round(moyenneGenerale * 100.0) / 100.0);
            model.addAttribute("nombreClasses", nombreClasses);
            
            // Calcul du taux de présence moyen
            int totalCoursAttendus = totalAbsences + totalRetards + (totalNotes * 2); // Estimation
            double tauxPresence = totalCoursAttendus > 0 ? 
                ((double) (totalCoursAttendus - totalAbsences - totalRetards) / totalCoursAttendus * 100) : 100;
            model.addAttribute("tauxPresence", Math.round(tauxPresence * 100.0) / 100.0);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du profil: " + e.getMessage());
            model.addAttribute("parent", null);
            model.addAttribute("nombreEnfants", 0);
            model.addAttribute("totalNotes", 0);
            model.addAttribute("totalAbsences", 0);
            model.addAttribute("totalRetards", 0);
            model.addAttribute("moyenneGenerale", 0);
            model.addAttribute("nombreClasses", 0);
            model.addAttribute("tauxPresence", 0);
        }
        
        return "parent/profil";
    }

    @GetMapping("/rendez-vous")
    public String rendezVous(Authentication authentication, Model model) {
        try {
            String email = authentication.getName();
            var parent = parentService.getParentByEmail(email);
            
            if (parent == null) {
                model.addAttribute("error", "Parent non trouvé");
                return "parent/rendez-vous";
            }
            
            model.addAttribute("parent", parent);
            model.addAttribute("enfants", parent.getEnfants());
            
            // Récupérer tous les enseignants pour le formulaire
            var enseignants = enseignantService.getAllEnseignants();
            model.addAttribute("enseignants", enseignants);
            
            // Charger, séparer et trier les rendez-vous du parent
            var tousRendezVous = rendezVousService.getRendezVousByParent(parent.getId());
            var maintenant = java.time.LocalDateTime.now();

            var rendezVousAVenir = tousRendezVous.stream()
                    .filter(r -> r.getDateHeure() != null && r.getDateHeure().isAfter(maintenant))
                    .sorted(java.util.Comparator.comparing(RendezVousDTO::getDateHeure))
                    .collect(java.util.stream.Collectors.toList());

            var rendezVousPasses = tousRendezVous.stream()
                    .filter(r -> r.getDateHeure() != null && !r.getDateHeure().isAfter(maintenant))
                    .sorted(java.util.Comparator.comparing(RendezVousDTO::getDateHeure).reversed())
                    .collect(java.util.stream.Collectors.toList());

            model.addAttribute("rendezVousAVenir", rendezVousAVenir);
            model.addAttribute("rendezVousPasses", rendezVousPasses);

            // Statistiques dynamiques basées sur statut si disponible
            int totalEnAttente = (int) tousRendezVous.stream()
                    .filter(r -> r.getStatut() == null || r.getStatut().name().equals("PENDING"))
                    .count();
            int totalAnnules = (int) tousRendezVous.stream()
                    .filter(r -> r.getStatut() != null && (r.getStatut().name().equals("DECLINED") || r.getStatut().name().equals("CANCELLED")))
                    .count();
            int totalTermines = (int) tousRendezVous.stream()
                    .filter(r -> r.getStatut() != null && r.getStatut().name().equals("COMPLETED"))
                    .count();
            int totalProgrammes = (int) rendezVousAVenir.stream()
                    .filter(r -> r.getStatut() == null || r.getStatut().name().equals("ACCEPTED") || r.getStatut().name().equals("PENDING"))
                    .count();

            model.addAttribute("totalProgrammes", totalProgrammes);
            model.addAttribute("totalTermines", totalTermines);
            model.addAttribute("totalEnAttente", totalEnAttente);
            model.addAttribute("totalAnnules", totalAnnules);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des rendez-vous: " + e.getMessage());
            model.addAttribute("parent", null);
            model.addAttribute("enfants", java.util.Collections.emptyList());
            model.addAttribute("enseignants", java.util.Collections.emptyList());
            model.addAttribute("rendezVousAVenir", java.util.Collections.emptyList());
            model.addAttribute("rendezVousPasses", java.util.Collections.emptyList());
            model.addAttribute("totalProgrammes", 0);
            model.addAttribute("totalTermines", 0);
            model.addAttribute("totalEnAttente", 0);
            model.addAttribute("totalAnnules", 0);
        }
        
        return "parent/rendez-vous";
    }

    @GetMapping("/api/enseignants-par-enfant/{enfantId}")
    @ResponseBody
    public List<EnseignantDTO> getEnseignantsParEnfant(@PathVariable Long enfantId) {
        try {
            var enfant = eleveService.getEleveById(enfantId);
            if (enfant != null) {
                log.debug("DEBUG: Enfant trouvé: " + enfant.getNom() + " " + enfant.getPrenom());
                
                if (enfant.getClasse() != null) {
                    log.debug("DEBUG: Classe de l'enfant: " + enfant.getClasse().getNom() + " (ID: " + enfant.getClasse().getId() + ")");
                    
                    // Approche 1: Essayer via les cours de la classe
                    var coursClasse = coursService.getCoursByClasse(enfant.getClasse().getId());
                    log.debug("DEBUG: Cours trouvés pour la classe: " + coursClasse.size());
                    
                    if (!coursClasse.isEmpty()) {
                        var enseignantsViaCours = coursClasse.stream()
                            .map(cours -> cours.getEnseignant())
                            .filter(ens -> ens != null)
                            .distinct()
                            .collect(Collectors.toList());
                        
                        log.debug("DEBUG: Enseignants via cours: " + enseignantsViaCours.size());
                        
                        if (!enseignantsViaCours.isEmpty()) {
                            return enseignantsViaCours;
                        }
                    }
                    
                    // Approche 2: Fallback vers relation directe enseignant-classe
                    var enseignantsParClasse = enseignantService.getEnseignantsByClasse(enfant.getClasse().getId());
                    log.debug("DEBUG: Enseignants trouvés par classe: " + enseignantsParClasse.size());
                    
                    if (!enseignantsParClasse.isEmpty()) {
                        return enseignantsParClasse;
                    }
                    
                    // Approche 3: Tous les enseignants actifs
                    var tousEnseignants = enseignantService.getAllEnseignants();
                    log.debug("DEBUG: Total enseignants dans la base: " + tousEnseignants.size());
                    
                    // Filtrer les enseignants qui ont au moins une classe ou matière assignée
                    var enseignantsActifs = tousEnseignants.stream()
                        .filter(ens -> (ens.getClasses() != null && !ens.getClasses().isEmpty()) || 
                                      (ens.getMatieres() != null && !ens.getMatieres().isEmpty()))
                        .collect(Collectors.toList());
                    
                    log.debug("DEBUG: Enseignants actifs (avec classes/matières): " + enseignantsActifs.size());
                    
                    return enseignantsActifs.isEmpty() ? tousEnseignants : enseignantsActifs;
                } else {
                    log.debug("DEBUG: Enfant sans classe assignée");
                    return enseignantService.getAllEnseignants();
                }
            } else {
                log.debug("DEBUG: Enfant non trouvé avec ID: " + enfantId);
            }
            return java.util.Collections.emptyList();
        } catch (Exception e) {
            log.error("DEBUG: Erreur dans getEnseignantsParEnfant: " + e.getMessage(), e);
            return enseignantService.getAllEnseignants(); // Fallback vers tous les enseignants
        }
    }

    @PostMapping("/rendez-vous/nouveau")
    public String nouveauRendezVous(@RequestParam("enfantId") Long enfantId,
                                   @RequestParam("enseignantId") Long enseignantId,
                                   @RequestParam("date") String date,
                                   @RequestParam("heure") String heure,
                                   @RequestParam("motif") String motif,
                                   Authentication authentication,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        try {
            String email = authentication.getName();
            var parent = parentService.getParentByEmail(email);
            
            if (parent == null) {
                redirectAttributes.addFlashAttribute("error", "Parent non trouvé");
                return "redirect:/parent/rendez-vous";
            }
            
            // Créer le rendez-vous
            var enseignant = enseignantService.getEnseignantById(enseignantId);
            if (enseignant == null) {
                redirectAttributes.addFlashAttribute("error", "Enseignant non trouvé");
                return "redirect:/parent/rendez-vous";
            }
            
            // Combiner date et heure
            LocalDateTime dateHeure = LocalDateTime.of(
                LocalDate.parse(date), 
                LocalTime.parse(heure)
            );
            
            // Créer le DTO
            RendezVousDTO rendezVousDTO = RendezVousDTO.builder()
                .parent(ParentLightDTO.builder()
                    .id(parent.getId())
                    .nom(parent.getNom())
                    .prenom(parent.getPrenom())
                    .build())
                .enseignant(EnseignantLightDTO.builder()
                    .id(enseignant.getId())
                    .nom(enseignant.getNom())
                    .prenom(enseignant.getPrenom())
                    .build())
                .dateHeure(dateHeure)
                .motif(motif)
                .build();
            
            // Sauvegarder
            rendezVousService.addRendezVous(rendezVousDTO);
            
            redirectAttributes.addFlashAttribute("success", "Votre demande de rendez-vous a été créée avec succès.");
            
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur lors de la création du rendez-vous: " + e.getMessage());
        }
        
        return "redirect:/parent/rendez-vous";
    }

    @PostMapping("/absences/justifier")
    public String justifierAbsence(@RequestParam("absenceId") Long absenceId,
                                   @RequestParam("enfantId") Long enfantId,
                                   @RequestParam("motif") String motif,
                                   Model model,
                                   Principal principal) {
        try {
            // Sécurité de base: vérifier que le parent connecté possède bien l'enfant
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null || parent.getEnfants() == null || parent.getEnfants().stream().noneMatch(e -> e.getId().equals(enfantId))) {
                model.addAttribute("error", "Accès non autorisé à cet enfant");
                return "redirect:/parent/enfant/" + enfantId + "/absences";
            }

            // Mettre à jour le statut et le motif
            absenceService.modifierAbsence(absenceId, AbsenceStatus.JUSTIFIED.name(), motif);
            model.addAttribute("success", "L'absence a été justifiée avec succès.");
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la justification de l'absence: " + e.getMessage());
        }
        return "redirect:/parent/enfant/" + enfantId + "/absences";
    }

    // ================== BANQUE PARENT ==================
    @GetMapping("/banque")
    public String banque(Model model, Principal principal) {
        try {
            // Parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            model.addAttribute("parent", parent);

            // Enfants pour le paiement d'inscription
            var enfants = parent != null ? parent.getEnfants() : java.util.Collections.<EleveDTO>emptyList();
            model.addAttribute("enfants", enfants);

            // Préparer le formulaire de création client v1
            if (!model.containsAttribute("parentCustomerForm")) {
                model.addAttribute("parentCustomerForm", new ParentCustomerForm());
            }

            // Liste des banques (ne pas bloquer ni spammer les logs si rate-limit)
            try {
                var banks = bankIntegrationService.listBanks();
                model.addAttribute("banks", banks != null ? banks : java.util.Collections.emptyList());
            } catch (Exception ignored) {
                model.addAttribute("banks", java.util.Collections.emptyList());
            }

            // Optionnel: éviter erreur Thymeleaf si la vue attend accountTypes
            if (!model.containsAttribute("accountTypes")) {
                model.addAttribute("accountTypes", java.util.Collections.emptyList());
            }

// Identifiants locaux: priorité au NUMÉRO (API publique), fallback par ID (API intégration)
            String parentAccountId = null;
            String parentAccountNumber = null;

            if (parent != null) {
                if (parent.getCompteBancaireNumero() != null && !parent.getCompteBancaireNumero().isBlank()) {
                    parentAccountNumber = parent.getCompteBancaireNumero();
                }
                if (parent.getCompteBancaireId() != null && !parent.getCompteBancaireId().isBlank()) {
                    parentAccountId = parent.getCompteBancaireId();
                }
            }

// Fallback: utiliser la propriété si le numéro n'est pas encore lié en base
            if ((parentAccountNumber == null || parentAccountNumber.isBlank())
                    && parentAccountNumberOverride != null && !parentAccountNumberOverride.isBlank()) {
                parentAccountNumber = parentAccountNumberOverride;
//                model.addAttribute("warning", "Aucun compte parent lié trouvé, utilisation du numéro configuré (fallback).");
            }

// Auto-liaison: tenter de récupérer par personId et persister localement
            if ((parentAccountNumber == null || parentAccountNumber.isBlank()) && parent != null) {
                try {
                    var accInfo = bankIntegrationService.getAccountByPersonId(parent.getId());
                    if (accInfo != null && accInfo.getAccountNumber() != null && !accInfo.getAccountNumber().isBlank()) {
                        parentAccountNumber = accInfo.getAccountNumber();
                        // Persister côté parent
                        parent.setCompteBancaireNumero(parentAccountNumber);
                        parent.setCompteBancaireId(accInfo.getAccountId());
                        parent.setCompteBancaireActif(Boolean.TRUE);
                        parent.setDateCreationCompteBancaire(java.time.LocalDate.now());
                        parentService.updateParent(parent.getId(), parent);
                        model.addAttribute("success", "Compte parent auto-lié depuis la banque.");
                    }
                } catch (Exception ignored) {}
            }

            model.addAttribute("parentAccountId", parentAccountId);
            model.addAttribute("parentAccountNumber", parentAccountNumber);

// Charger infos via NUMÉRO si dispo, sinon via ID
            if (parentAccountNumber != null && !parentAccountNumber.isBlank()) {
                var balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(parentAccountNumber);
                model.addAttribute("balance", balance);

                var transactions = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                        parentAccountNumber, null, null, null, 20);
                model.addAttribute("transactions", transactions);
            } else if (parentAccountId != null && !parentAccountId.isBlank()) {
                // Fallback legacy: via accountId (peut 404 si ce n'est pas un ID valide)
                var accountInfo = bankIntegrationService.getAccount(parentAccountId);
                model.addAttribute("accountInfo", accountInfo);

                var balance = bankIntegrationService.getBalance(parentAccountId);
                model.addAttribute("balance", balance);

                var transactions = bankIntegrationService.getTransactions(parentAccountId, null, null, null, null);
                model.addAttribute("transactions", transactions);
            } else {
                model.addAttribute("warning", "Aucun compte bancaire lié. Créez votre compte via le formulaire ci-dessous.");
            }

              // Debug
            log.debug("[DBG] banque(): parentEmail=" + (parent != null ? parent.getEmail() : "null")
                    + " accountId=" + parentAccountId
                    + " accountNumber=" + parentAccountNumber);

            model.addAttribute("parentAccountId", parentAccountId);
            model.addAttribute("parentAccountNumber", parentAccountNumber);

            // Charger infos via NUMÉRO si dispo, sinon via ID
            if (parentAccountNumber != null) {
                // Solde + transactions par numéro de compte
                var balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(parentAccountNumber);
                model.addAttribute("balance", balance);

                var transactions = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                        parentAccountNumber, null, null, null, null);
                model.addAttribute("transactions", transactions);
            } else if (parentAccountId != null) {
                // Fallback: via accountId
                var accountInfo = bankIntegrationService.getAccount(parentAccountId);
                model.addAttribute("accountInfo", accountInfo);

                var balance = bankIntegrationService.getBalance(parentAccountId);
                model.addAttribute("balance", balance);

                var transactions = bankIntegrationService.getTransactions(parentAccountId, null, null, null, null);
                model.addAttribute("transactions", transactions);
            } else {
                model.addAttribute("warning", "Aucun compte bancaire lié. Créez votre compte via le formulaire ci-dessous.");
            }

            // Debug
            log.debug("[DBG] banque(): parentEmail=" + (parent != null ? parent.getEmail() : "null")
                    + " accountId=" + parentAccountId
                    + " accountNumber=" + parentAccountNumber);
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'espace bancaire: " + e.getMessage());
            model.addAttribute("enfants", java.util.Collections.emptyList());
        }
        return "parent/banque";
    }



    @PostMapping("/banque/payer-inscription")
    public String payerInscription(
            @RequestParam("enfantId") Long enfantId,
            @RequestParam("montant") String montant,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "academicYear", required = false) String academicYearParam,
            @RequestParam(value = "period", required = false) String periodParam,
            Principal principal,
            RedirectAttributes redirectAttributes
    ) {
        try {
            // 1) Parent connecté
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null) {
                redirectAttributes.addFlashAttribute("error", "Parent non trouvé.");
                return "redirect:/parent/banque";
            }

            // 2) Numéro de compte parent (String)
            String parentAccountNumber = parent.getCompteBancaireNumero();
            if ((parentAccountNumber == null || parentAccountNumber.isBlank())
                    && parentAccountNumberOverride != null && !parentAccountNumberOverride.isBlank()) {
                parentAccountNumber = parentAccountNumberOverride;
            }
            if (parentAccountNumber == null || parentAccountNumber.isBlank()) {
                redirectAttributes.addFlashAttribute("error", "Aucun compte bancaire parent n'est lié.");
                return "redirect:/parent/banque";
            }

            // 3) Establishment ID (config requis)
            String establishmentId = schoolEstablishmentId;
            if (establishmentId == null || establishmentId.isBlank()) {
                redirectAttributes.addFlashAttribute("error", "L'identifiant de l'établissement n'est pas configuré (school.establishment-id).");
                return "redirect:/parent/banque";
            }

            // 4) Student ID attendu par l'API (si vous avez un code externe/matricule, utilisez-le ici)
            // Exemple simple: "ETU-" + enfantId
            String studentExternalId = "ETU-" + enfantId;

            // 5) Amount numérique (ex: 150000). On accepte nombre entier ou décimal.
            Number amountNumber;
            try {
                montant = montant.trim();
                if (montant.contains(".") || montant.contains(",")) {
                    // Normaliser la virgule en point si besoin
                    montant = montant.replace(',', '.');
                    amountNumber = new java.math.BigDecimal(montant);
                } else {
                    amountNumber = Long.parseLong(montant);
                }
            } catch (Exception parseEx) {
                redirectAttributes.addFlashAttribute("error", "Montant invalide. Veuillez saisir un nombre.");
                return "redirect:/parent/banque";
            }

            // 6) Année académique et période
            String academicYear = (academicYearParam != null && !academicYearParam.isBlank())
                    ? academicYearParam : (defaultAcademicYear != null ? defaultAcademicYear : "2025-2026");
            String period = (periodParam != null && !periodParam.isBlank())
                    ? periodParam : "Premier trimestre";

            // 7) Description (optionnelle)
            String desc = (description == null || description.isBlank())
                    ? ("Frais d'inscription élève " + studentExternalId)
                    : description;

            // 8) Appel de l’API intégration (plus de PK requis, on passe des champs fonctionnels)
            var resp = bankIntegrationService.processTuitionPayment(
                    parentAccountNumber,    // parent_account_number (String)
                    establishmentId,        // establishment_id (String)
                    studentExternalId,      // student_id (String)
                    amountNumber,           // amount (Number)
                    academicYear,           // academic_year (String)
                    period                  // period (String)
            );

            Object success = resp.get("success");
            if (success instanceof Boolean && (Boolean) success) {
                String ref = String.valueOf(resp.getOrDefault("reference", "N/A"));
                redirectAttributes.addFlashAttribute("success",
                        "Paiement d'inscription effectué avec succès (réf: " + ref + ").");
            } else {
                String errMsg = String.valueOf(resp.getOrDefault("message",
                        resp.getOrDefault("error", "Échec inconnu")));
                redirectAttributes.addFlashAttribute("error", "Échec du paiement: " + errMsg);
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Erreur lors du paiement: " + e.getMessage());
        }
        return "redirect:/parent/banque";
    }
    // ================== BANQUE API TEMPS RÉEL (AJAX) ==================
    @GetMapping("/api/banque/balance")
    @ResponseBody
    public BalanceDTO apiBalance(Principal principal) {
        try {
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null || parent.getId() == null) return null;
            var acc = bankIntegrationService.getAccountByPersonId(parent.getId());
            if (acc == null || acc.getAccountId() == null || acc.getAccountId().isBlank()) return null;
            return bankIntegrationService.getBalance(acc.getAccountId());
        } catch (Exception e) {
            return null;
        }
    }

    @GetMapping("/api/banque/transactions")
    @ResponseBody
    public List<TransactionDTO> apiTransactions(Principal principal,
                                                @RequestParam(value = "page", required = false) Integer page,
                                                @RequestParam(value = "size", required = false) Integer size,
                                                @RequestParam(value = "from", required = false) String from,
                                                @RequestParam(value = "to", required = false) String to) {
        try {
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null || parent.getId() == null) return java.util.Collections.emptyList();
            var acc = bankIntegrationService.getAccountByPersonId(parent.getId());
            if (acc == null || acc.getAccountId() == null || acc.getAccountId().isBlank()) return java.util.Collections.emptyList();
            return bankIntegrationService.getTransactions(acc.getAccountId(), page, size, from, to);
        } catch (Exception e) {
            return java.util.Collections.emptyList();
        }
    }





}