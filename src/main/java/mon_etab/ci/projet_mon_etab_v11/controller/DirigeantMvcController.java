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

/** Espace dirigeant : tableau de bord, statistiques et profil. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantMvcController {

    private final DirigeantService dirigeantService;
    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final CoursService coursService;
    private final NoteService noteService;
    private final AbsenceService absenceService;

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
            log.debug("=== DEBUG RÉPARTITION PAR CLASSE ===");
            for (var classe : classes) {
                var elevesClasse = eleveService.getElevesByClasse(classe.getId());
                log.debug("Classe: " + classe.getNom() + " - Nombre d'élèves: " + elevesClasse.size());
                elevesClasse.forEach(e -> log.debug("  - " + e.getPrenom() + " " + e.getNom()));
                repartitionParClasse.put(classe.getNom(), elevesClasse.size());
            }
            log.debug("Map finale: " + repartitionParClasse);
            log.debug("=====================================");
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
            log.debug("=== DEBUG COURS ORGANISÉS ===");
            log.debug("Nombre total de cours dans la BD: " + tousCours.size());
            tousCours.forEach(c -> log.debug("  - Cours: " + c.getMatiere() + " (Classe: " + c.getClasse() + ")"));
            log.debug("=============================");
            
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
}
