package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/eleve")
@RequiredArgsConstructor
@Slf4j
public class EleveMvcController {

    private final EleveService eleveService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final CoursService coursService;
    private final EvaluationService evaluationService;

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        try {
            // Récupérer l'élève connecté par son email
            EleveDTO eleve = eleveService.getEleveByEmail(principal.getName());
            model.addAttribute("eleve", eleve);
            
            // Récupérer les notes récentes (toutes les notes pour le moment)
            List<NoteDTO> notesRecentes = noteService.getNotesByEleve(eleve.getId());
            model.addAttribute("notesRecentes", notesRecentes);
            
            // Récupérer les absences récentes
            List<AbsenceDTO> absencesRecentes = absenceService.getAbsencesByEleve(eleve.getId());
            model.addAttribute("absencesRecentes", absencesRecentes);
            
            // Journée de cours, prochain cours et moyenne du trimestre
            var auj = java.time.LocalDate.now();
            List<CoursDTO> coursDuJour = List.of();
            if (eleve.getClasse() != null) {
                try {
                    coursDuJour = coursService.getCoursByClasse(eleve.getClasse().getId()).stream()
                            .filter(c -> c.getJour() == auj.getDayOfWeek() && c.getHeureDebut() != null)
                            .sorted(java.util.Comparator.comparing(CoursDTO::getHeureDebut)).toList();
                } catch (Exception ignore) {
                    // facultatif
                }
            }
            model.addAttribute("coursDuJour", coursDuJour);
            model.addAttribute("hero", AccueilController.hero(coursDuJour, false));
            model.addAttribute("maintenant", java.time.LocalTime.now());
            var courant = mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.fromDate(auj);
            model.addAttribute("trimestre", switch (courant.ordinal()) { case 0 -> "1er trimestre"; case 1 -> "2e trimestre"; default -> "3e trimestre"; });
            Double moyenne = null;
            try {
                moyenne = noteService.calculerMoyenneTrimestrielle(eleve.getId(), courant);
            } catch (Exception ignore) {
                // pas encore de note
            }
            model.addAttribute("moyenne", moyenne != null && moyenne > 0 ? moyenne : null);
            var tri = new java.util.ArrayList<>(notesRecentes);
            tri.sort(java.util.Comparator.comparing(NoteDTO::getId, java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())).reversed());
            model.addAttribute("notesRecentes", tri);
            model.addAttribute("aJustifier", absencesRecentes.stream()
                    .filter(a -> a.getStatut() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus.UNJUSTIFIED).count());

            // Récupérer les évaluations à venir pour la classe de l'élève
            if (eleve.getClasse() != null) {
                List<EvaluationDTO> evaluationsAVenir = evaluationService.getEvaluationsAVenirPourClasse(eleve.getClasse().getId());
                model.addAttribute("evaluationsAVenir", evaluationsAVenir);
            } else {
                model.addAttribute("evaluationsAVenir", List.of());
            }
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du tableau de bord: " + e.getMessage());
            model.addAttribute("eleve", null);
            model.addAttribute("notesRecentes", List.of());
            model.addAttribute("absencesRecentes", List.of());
            model.addAttribute("evaluationsAVenir", List.of());
            model.addAttribute("coursDuJour", List.of());
            model.addAttribute("maintenant", java.time.LocalTime.now());
            model.addAttribute("aJustifier", 0L);
        }
        
        return "eleve/dashboard";
    }

    @GetMapping("/notes")
    public String notes(Model model, Principal principal) {
        try {
            // Récupérer l'élève connecté
            EleveDTO eleve = eleveService.getEleveByEmail(principal.getName());
            model.addAttribute("eleve", eleve);

            log.debug("🔍 DEBUG - Élève connecté: " + eleve.getNom() + " " + eleve.getPrenom() + " (ID: " + eleve.getId() + ")");

            // Utiliser la nouvelle méthode qui fonctionne avec NoteEvaluation
            List<NotesParMatiereDTO> notesParMatiereT1 = noteService.getNotesGroupeesParMatiere(eleve.getId(), Trimestre.TRIMESTRE1);
            List<NotesParMatiereDTO> notesParMatiereT2 = noteService.getNotesGroupeesParMatiere(eleve.getId(), Trimestre.TRIMESTRE2);
            List<NotesParMatiereDTO> notesParMatiereT3 = noteService.getNotesGroupeesParMatiere(eleve.getId(), Trimestre.TRIMESTRE3);

            log.debug("🔍 DEBUG - NotesParMatiere: T1=" + notesParMatiereT1.size() + ", T2=" + notesParMatiereT2.size() + ", T3=" + notesParMatiereT3.size());

            // Extraire toutes les notes individuelles pour chaque trimestre
            List<NoteDTO> notesT1 = new ArrayList<>();
            for (NotesParMatiereDTO notesMatiere : notesParMatiereT1) {
                notesT1.addAll(notesMatiere.getNotes());
            }

            List<NoteDTO> notesT2 = new ArrayList<>();
            for (NotesParMatiereDTO notesMatiere : notesParMatiereT2) {
                notesT2.addAll(notesMatiere.getNotes());
            }

            List<NoteDTO> notesT3 = new ArrayList<>();
            for (NotesParMatiereDTO notesMatiere : notesParMatiereT3) {
                notesT3.addAll(notesMatiere.getNotes());
            }

            log.debug("🔍 DEBUG - Notes extraites: T1=" + notesT1.size() + ", T2=" + notesT2.size() + ", T3=" + notesT3.size());

            // Afficher le détail de chaque note pour T1
            for (NoteDTO note : notesT1) {
                log.debug("  📝 Note T1: " + note.getValeur() + "/20 - " + 
                    (note.getMatiere() != null ? note.getMatiere().getNom() : "Matière null") + 
                    " - Type: " + note.getType() + 
                    " - Appréciation: " + note.getAppreciation());
            }

            model.addAttribute("notesT1", notesT1);
            model.addAttribute("notesT2", notesT2);
            model.addAttribute("notesT3", notesT3);

            // Calculer moyennes générales par trimestre
            Double moyenneT1 = noteService.calculerMoyenneTrimestrielle(eleve.getId(), Trimestre.TRIMESTRE1);
            Double moyenneT2 = noteService.calculerMoyenneTrimestrielle(eleve.getId(), Trimestre.TRIMESTRE2);
            Double moyenneT3 = noteService.calculerMoyenneTrimestrielle(eleve.getId(), Trimestre.TRIMESTRE3);

            log.debug("🔍 DEBUG - Moyennes: T1=" + moyenneT1 + ", T2=" + moyenneT2 + ", T3=" + moyenneT3);

            model.addAttribute("moyenneT1", moyenneT1);
            model.addAttribute("moyenneT2", moyenneT2);
            model.addAttribute("moyenneT3", moyenneT3);

        } catch (Exception e) {
            log.error("❌ ERREUR dans notes(): " + e.getMessage(), e);
            model.addAttribute("error", "Erreur lors du chargement des notes: " + e.getMessage());
            model.addAttribute("eleve", null);
            model.addAttribute("notesT1", new ArrayList<NoteDTO>());
            model.addAttribute("notesT2", new ArrayList<NoteDTO>());
            model.addAttribute("notesT3", new ArrayList<NoteDTO>());
            model.addAttribute("moyenneT1", 0.0);
            model.addAttribute("moyenneT2", 0.0);
            model.addAttribute("moyenneT3", 0.0);
        }
        
        return "eleve/notes";
    }

    @GetMapping("/absences")
    public String absences(Model model, Principal principal) {
        try {
            // Récupérer l'élève connecté
            EleveDTO eleve = eleveService.getEleveByEmail(principal.getName());
            model.addAttribute("eleve", eleve);
            
            // Récupérer toutes les absences de l'élève
            List<AbsenceDTO> absences = absenceService.getAbsencesByEleve(eleve.getId());
            model.addAttribute("absences", absences);
            
            // Calculer les statistiques
            long nbAbsences = absences.stream()
                .filter(a -> a.getType() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.ABSENCE)
                .count();
            
            long nbRetards = absences.stream()
                .filter(a -> a.getType() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.LATE)
                .count();
            
            // Calculer le taux d'absence (on estime 20 cours par semaine * 30 semaines = 600 cours par an)
            // TODO: Améliorer ce calcul en récupérant le nombre réel de cours
            int nbCoursTotal = 600; // Estimation
            double tauxAbsence = (double) nbAbsences / nbCoursTotal * 100;
            
            // Absences récentes (dernières 10)
            List<AbsenceDTO> absencesRecentes = absences.stream()
                .sorted((a, b) -> b.getDate().compareTo(a.getDate()))
                .limit(10)
                .toList();
            
            // Absences non justifiées
            long nbAbsencesNonJustifiees = absences.stream()
                .filter(a -> a.getStatut() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus.UNJUSTIFIED)
                .count();
            
            model.addAttribute("nbAbsences", nbAbsences);
            model.addAttribute("nbRetards", nbRetards);
            model.addAttribute("tauxAbsence", String.format("%.1f", tauxAbsence));
            model.addAttribute("absencesRecentes", absencesRecentes);
            model.addAttribute("nbAbsencesNonJustifiees", nbAbsencesNonJustifiees);
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des absences: " + e.getMessage());
            model.addAttribute("eleve", null);
            model.addAttribute("absences", List.of());
            model.addAttribute("nbAbsences", 0);
            model.addAttribute("nbRetards", 0);
            model.addAttribute("tauxAbsence", "0.0");
            model.addAttribute("absencesRecentes", List.of());
            model.addAttribute("nbAbsencesNonJustifiees", 0);
        }
        
        return "eleve/absences";
    }

    @GetMapping("/emploi-du-temps")
    public String emploiDuTemps(Model model, Principal principal) {
        try {
            // Récupérer l'élève connecté
            EleveDTO eleve = eleveService.getEleveByEmail(principal.getName());
            model.addAttribute("eleve", eleve);
            
            // Récupérer les cours de la classe de l'élève
            if (eleve.getClasse() != null) {
                var cours = coursService.getCoursByClasse(eleve.getClasse().getId());
                model.addAttribute("cours", cours);
                
                // Récupérer les évaluations à venir pour la classe
                List<EvaluationDTO> evaluationsAVenir = evaluationService.getEvaluationsAVenirPourClasse(eleve.getClasse().getId());
                model.addAttribute("evaluationsAVenir", evaluationsAVenir);
                
                // Récupérer les évaluations d'aujourd'hui
                List<EvaluationDTO> evaluationsAujourdhui = evaluationService.getEvaluationsAujourdhui(eleve.getClasse().getId());
                model.addAttribute("evaluationsAujourdhui", evaluationsAujourdhui);
            } else {
                model.addAttribute("cours", List.of());
                model.addAttribute("evaluationsAVenir", List.of());
                model.addAttribute("evaluationsAujourdhui", List.of());
            }
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'emploi du temps: " + e.getMessage());
            model.addAttribute("eleve", null);
            model.addAttribute("cours", List.of());
            model.addAttribute("evaluationsAVenir", List.of());
            model.addAttribute("evaluationsAujourdhui", List.of());
        }
        
        return "eleve/emploi-du-temps";
    }

    @GetMapping("/profil")
    public String profil(Model model, Principal principal) {
        try {
            // Récupérer l'élève connecté avec toutes ses informations
            EleveDTO eleve = eleveService.getEleveByEmail(principal.getName());
            model.addAttribute("eleve", eleve);
            
            // Calculer quelques statistiques pour la carte
            if (eleve != null) {
                // Récupérer les absences pour les stats
                List<AbsenceDTO> absences = absenceService.getAbsencesByEleve(eleve.getId());
                long nbAbsences = absences.stream()
                    .filter(a -> a.getType() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.ABSENCE)
                    .count();
                long nbRetards = absences.stream()
                    .filter(a -> a.getType() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.LATE)
                    .count();
                
                // Récupérer les notes pour calculer la moyenne
                List<NoteDTO> notes = noteService.getNotesByEleve(eleve.getId());
                double moyenneGenerale = notes.isEmpty() ? 0.0 : 
                    notes.stream().mapToDouble(n -> n.getValeur()).average().orElse(0.0);
                
                model.addAttribute("nbAbsences", nbAbsences);
                model.addAttribute("nbRetards", nbRetards);
                model.addAttribute("moyenneGenerale", String.format("%.2f", moyenneGenerale));
                model.addAttribute("nbNotes", notes.size());
                
                // Générer un numéro d'élève basé sur l'ID
                String numeroEleve = String.format("ELV%05d", eleve.getId());
                model.addAttribute("numeroEleve", numeroEleve);
                
                // Année scolaire actuelle
                int anneeActuelle = java.time.Year.now().getValue();
                String anneeScolaire = (anneeActuelle - 1) + "-" + anneeActuelle;
                model.addAttribute("anneeScolaire", anneeScolaire);
            }
            
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du profil: " + e.getMessage());
            model.addAttribute("eleve", null);
            model.addAttribute("nbAbsences", 0);
            model.addAttribute("nbRetards", 0);
            model.addAttribute("moyenneGenerale", "0.00");
            model.addAttribute("nbNotes", 0);
            model.addAttribute("numeroEleve", "ELV00000");
            model.addAttribute("anneeScolaire", "2023-2024");
        }
        
        return "eleve/profil";
    }

    @GetMapping("/test-notes")
    @ResponseBody
    public String testNotes(Principal principal) {
        try {
            EleveDTO eleve = eleveService.getEleveByEmail(principal.getName());
            StringBuilder result = new StringBuilder();
            
            result.append("=== TEST NOTES ÉLÈVE ===\n");
            result.append("Élève: ").append(eleve.getNom()).append(" ").append(eleve.getPrenom()).append(" (ID: ").append(eleve.getId()).append(")\n\n");
            
            // Test avec getNotesGroupeesParMatiere
            List<NotesParMatiereDTO> notesParMatiereT1 = noteService.getNotesGroupeesParMatiere(eleve.getId(), Trimestre.TRIMESTRE1);
            result.append("NotesParMatiere T1: ").append(notesParMatiereT1.size()).append(" matières\n");
            
            for (NotesParMatiereDTO notesMatiere : notesParMatiereT1) {
                result.append("  - Matière: ").append(notesMatiere.getMatiere().getNom()).append("\n");
                result.append("    Notes: ").append(notesMatiere.getNotes().size()).append("\n");
                for (NoteDTO note : notesMatiere.getNotes()) {
                    result.append("      * ").append(note.getValeur()).append("/20 - ").append(note.getType()).append(" - ").append(note.getAppreciation()).append("\n");
                }
            }
            
            // Test avec getNotesByEleveAndTrimestre
            List<NoteDTO> notesDirectes = noteService.getNotesByEleveAndTrimestre(eleve.getId(), Trimestre.TRIMESTRE1);
            result.append("\nNotes directes T1: ").append(notesDirectes.size()).append("\n");
            for (NoteDTO note : notesDirectes) {
                result.append("  - ").append(note.getValeur()).append("/20 - ").append(note.getMatiere().getNom()).append(" - ").append(note.getType()).append("\n");
            }
            
            return result.toString();
            
        } catch (Exception e) {
            return "ERREUR: " + e.getMessage() + "\n" + java.util.Arrays.toString(e.getStackTrace());
        }
    }
}