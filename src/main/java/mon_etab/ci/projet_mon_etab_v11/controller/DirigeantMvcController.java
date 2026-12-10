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
    private final mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametresService;
    private final mon_etab.ci.projet_mon_etab_v11.service.PrerequisService prerequisService;
    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final CoursService coursService;
    private final MatiereService matiereService;
    private final mon_etab.ci.projet_mon_etab_v11.repository.FiliereRepository filiereRepository;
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

            // Guide de démarrage : étapes de configuration d'un établissement vierge
            int nbMatieres = matiereService.getAllMatieres().size();
            int nbCours = coursService.getAllCours().size();
            var etapes = new java.util.ArrayList<>(List.of(
                    new EtapeDemarrage("Renseigner l'établissement", "Nom, coordonnées, année scolaire, banque",
                            "/dirigeant/parametres", parametresService.identiteRenseignee(), null),
                    new EtapeDemarrage("Créer les classes", parametresService.filieresObligatoires() ? "L1 Informatique, M2 Finance…" : "6ème A, 5ème B, Terminale D…",
                            "/dirigeant/classes/nouvelle", !classes.isEmpty(), message(prerequisService.pourClasses())),
                    new EtapeDemarrage("Créer les matières", "Et fixer leurs coefficients par classe", "/dirigeant/matieres/nouvelle",
                            nbMatieres > 0, message(prerequisService.pourClassesEtMatieres())),
                    new EtapeDemarrage("Ajouter les enseignants", "Avec leurs matières et leurs classes", "/dirigeant/enseignants/nouveau",
                            !enseignants.isEmpty(), message(prerequisService.pourEnseignants())),
                    new EtapeDemarrage("Inscrire les " + parametresService.libelleEleve().toLowerCase() + "s", "Le compte parent est créé en même temps", "/dirigeant/eleves/nouveau",
                            !eleves.isEmpty(), message(prerequisService.pourEleves())),
                    new EtapeDemarrage("Planifier les cours", "Pour remplir les emplois du temps", "/dirigeant/cours/nouveau",
                            nbCours > 0, message(prerequisService.pourCours()))));
            if (parametresService.filieresObligatoires()) {
                etapes.add(1, new EtapeDemarrage("Créer les filières", "Informatique, Gestion, Droit… avec faculté et cycle",
                        "/dirigeant/filieres/nouvelle", filiereRepository.count() > 0, message(prerequisService.pourClassesEtMatieres())));
            }
            model.addAttribute("prerequisEleves", message(prerequisService.pourEleves()));
            model.addAttribute("prerequisCours", message(prerequisService.pourCours()));
            model.addAttribute("etapes", etapes);
            model.addAttribute("etapesFaites", etapes.stream().filter(EtapeDemarrage::fait).count());

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du tableau de bord: " + e.getMessage());
            model.addAttribute("etapes", List.of());
            model.addAttribute("etapesFaites", 0L);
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
            
            // Répartition par classe, dans l'ordre des classes
            Map<String, Integer> repartitionParClasse = new java.util.LinkedHashMap<>();
            for (var classe : classes) {
                repartitionParClasse.put(classe.getNom(), eleveService.getElevesByClasse(classe.getId()).size());
            }
            model.addAttribute("repartitionParClasse", repartitionParClasse);

            // Cours : volume hebdomadaire réel et répartition par matière
            List<CoursDTO> tousCours = coursService.getAllCours();
            int minutesHebdo = tousCours.stream().mapToInt(CoursDTO::getDureeEnMinutes).sum();
            model.addAttribute("coursHebdo", tousCours.size());
            model.addAttribute("heuresHebdo", minutesHebdo / 60.0);
            Map<String, Double> heuresParMatiere = new java.util.TreeMap<>();
            for (CoursDTO c : tousCours) {
                String matiere = c.getMatiere() != null && c.getMatiere().getNom() != null ? c.getMatiere().getNom() : "Sans matière";
                heuresParMatiere.merge(matiere, c.getDureeEnMinutes() / 60.0, Double::sum);
            }
            model.addAttribute("heuresParMatiere", heuresParMatiere);

            // Ratios d'encadrement
            model.addAttribute("elevesParEnseignant", enseignants.isEmpty() ? 0 : (double) eleves.size() / enseignants.size());
            model.addAttribute("elevesParClasse", classes.isEmpty() ? 0 : (double) eleves.size() / classes.size());
            model.addAttribute("absencesParEleve", eleves.isEmpty() ? 0 : (double) totalAbsences / eleves.size());
            model.addAttribute("elevesSansClasse", eleves.stream().filter(e -> e.getClasse() == null).count());
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des statistiques: " + e.getMessage());
            model.addAttribute("dirigeant", null);
            model.addAttribute("totalEleves", 0);
            model.addAttribute("totalEnseignants", 0);
            model.addAttribute("totalParents", 0);
            model.addAttribute("totalClasses", 0);
            model.addAttribute("totalNotes", 0);
            model.addAttribute("totalAbsences", 0);
            model.addAttribute("repartitionParClasse", Map.of());
            model.addAttribute("coursHebdo", 0);
            model.addAttribute("heuresHebdo", 0.0);
            model.addAttribute("heuresParMatiere", Map.of());
            model.addAttribute("elevesParEnseignant", 0);
            model.addAttribute("elevesParClasse", 0);
            model.addAttribute("absencesParEleve", 0);
            model.addAttribute("elevesSansClasse", 0);
        }
        
        return "dirigeant/statistiques";
    }

    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository utilisateurRepositoryProfil;
    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.service.DoubleAuthService envoiMailProfil;

    @GetMapping("/profil")
    public String profil(Model model, Principal principal, jakarta.servlet.http.HttpSession session) {
        var compteDA = utilisateurRepositoryProfil.findByEmail(principal.getName()).orElse(null);
        model.addAttribute("doubleAuthActive", compteDA != null && compteDA.isDoubleAuthActive());
        model.addAttribute("doubleAuthActivation", session.getAttribute(mon_etab.ci.projet_mon_etab_v11.service.DoubleAuthService.ACTIVATION));
        model.addAttribute("emailConfigure", envoiMailProfil.emailDisponible());
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
        } catch (Exception e) {
            // Personnel administratif : même page de profil, à partir de son compte
            var compte = utilisateurRepositoryProfil.findByEmail(principal.getName()).orElse(null);
            if (compte == null) {
                model.addAttribute("error", "Erreur lors du chargement du profil: " + e.getMessage());
            }
            model.addAttribute("dirigeant", compte);
        }
        
        return "dirigeant/profil";
    }

    /** Étape du guide de démarrage affiché sur le tableau de bord. */
    public record EtapeDemarrage(String titre, String detail, String lien, boolean fait, String bloquee) {}

    private static String message(mon_etab.ci.projet_mon_etab_v11.service.PrerequisService.Manque m) {
        return m == null ? null : m.message();
    }
}
