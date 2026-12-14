package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;

@Controller
@RequestMapping("/enseignant")
@RequiredArgsConstructor
public class EnseignantMvcController {

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;


    private final EnseignantService enseignantService;
    private final ClasseService classeService;
    private final CoursService coursService;
    private final NoteService noteService;
    private final AbsenceService absenceService;
    private final MatiereService matiereService;
    private final EleveService eleveService;
    private final EvaluationService evaluationService;
    private final mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire calendrier;



    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Récupérer les classes de l'enseignant
            var classes = classeService.getClassesByEnseignant(enseignant.getId());
            model.addAttribute("classes", classes);

            // Cours de la semaine, ceux du jour triés par heure, évaluations en attente de notes
            var cours = coursService.getCoursByEnseignant(enseignant.getId());
            model.addAttribute("cours", cours);
            var aujourdhui = java.time.LocalDate.now().getDayOfWeek();
            var coursDuJour = cours.stream()
                    .filter(c -> c.getJour() == aujourdhui && c.getHeureDebut() != null)
                    .sorted(java.util.Comparator.comparing(CoursDTO::getHeureDebut))
                    .toList();
            model.addAttribute("coursDuJour", coursDuJour);
            model.addAttribute("hero", AccueilController.hero(coursDuJour, true));
            model.addAttribute("maintenant", java.time.LocalTime.now());
            model.addAttribute("minutesHebdo", cours.stream().mapToInt(CoursDTO::getDureeEnMinutes).sum());
            // Volume horaire hebdomadaire de l'enseignant dans chaque classe
            model.addAttribute("minutesParClasse", cours.stream()
                    .filter(c -> c.getClasse() != null)
                    .collect(Collectors.groupingBy(c -> c.getClasse().getId(), Collectors.summingInt(CoursDTO::getDureeEnMinutes))));
            List<EvaluationDTO> aSaisirListe = List.of();
            List<EvaluationDTO> annoncees = List.of();
            try {
                aSaisirListe = evaluationService.getEvaluationsASaisirAvecFiltres(enseignant.getId(), null, null, null);
                annoncees = evaluationService.getEvaluationsAnnoncees(enseignant.getId());
            } catch (Exception ignore) {
                // indicateurs facultatifs
            }
            model.addAttribute("evaluationsASaisir", aSaisirListe.size());
            model.addAttribute("evaluationsASaisirListe", aSaisirListe.stream().limit(4).toList());
            model.addAttribute("evaluationsAnnoncees", annoncees.stream().limit(3).toList());

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du tableau de bord: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("classes", List.of());
            model.addAttribute("cours", List.of());
            model.addAttribute("coursDuJour", List.of());
            model.addAttribute("minutesHebdo", 0);
            model.addAttribute("evaluationsASaisir", 0);
            model.addAttribute("evaluationsASaisirListe", List.of());
            model.addAttribute("evaluationsAnnoncees", List.of());
            model.addAttribute("minutesParClasse", Map.of());
            model.addAttribute("maintenant", java.time.LocalTime.now());
        }

        return "enseignant/dashboard";
    }

    @GetMapping("/classes")
    public String classes(Model model, Principal principal) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Récupérer les classes de l'enseignant
            var classes = classeService.getClassesByEnseignant(enseignant.getId());
            model.addAttribute("classes", classes);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement des classes: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("classes", List.of());
        }

        return "enseignant/classes";
    }

    @GetMapping("/notes")
    public String notes(Model model, Principal principal, @RequestParam(required = false) Long classe) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Récupérer les classes de l'enseignant pour la saisie de notes
            var classes = classeService.getClassesByEnseignant(enseignant.getId());
            model.addAttribute("classes", classes);

            // Si une classe spécifique est demandée, la pré-sélectionner
            if (classe != null) {
                model.addAttribute("classeSelectionne", classe);
                var classeDto = classeService.getClasseById(classe);
                model.addAttribute("classeNom", classeDto.getNom());
            }

            // Récupérer les matières pour le formulaire
            var matieres = matiereService.getAllMatieres();
            model.addAttribute("matieres", matieres);

            // Récupérer les évaluations selon le workflow
            var evaluationsAnnoncees = evaluationService.getEvaluationsAnnoncees(enseignant.getId());
            var evaluationsASaisir = evaluationService.getEvaluationsASaisir(enseignant.getId());
            var evaluationsTerminees = evaluationService.getEvaluationsTerminees(enseignant.getId());

            model.addAttribute("evaluationsAnnoncees", evaluationsAnnoncees);
            model.addAttribute("evaluationsASaisir", evaluationsASaisir);
            model.addAttribute("evaluationsTerminees", evaluationsTerminees);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de la saisie des notes: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("classes", List.of());
            model.addAttribute("matieres", List.of());
            model.addAttribute("evaluationsAnnoncees", List.of());
            model.addAttribute("evaluationsASaisir", List.of());
            model.addAttribute("evaluationsTerminees", List.of());
        }

        return "enseignant/notes";
    }

    @GetMapping("/absences")
    public String absences(Model model, Principal principal) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Récupérer les classes de l'enseignant pour sélectionner les élèves
            var classes = classeService.getClassesByEnseignant(enseignant.getId());
            model.addAttribute("classes", classes);

            // Récupérer les absences récentes (ex: 20 dernières)
            // Uniquement les absences des classes de l'enseignant
            var idsClasses = classes.stream().map(ClasseDTO::getId).collect(java.util.stream.Collectors.toSet());
            var mesAbsences = absenceService.getAbsencesRecentes(500).stream()
                    .filter(a -> a.getEleve() != null && a.getEleve().getClasse() != null
                            && idsClasses.contains(a.getEleve().getClasse().getId()))
                    .toList();
            var absencesRecentes = mesAbsences.stream().limit(30).toList();
            var aujourdhui = java.time.LocalDate.now();
            java.util.Map<String, Object> stats = new java.util.HashMap<>();
            stats.put("absencesAujourdhui", mesAbsences.stream().filter(a -> aujourdhui.equals(a.getDate())
                    && a.getType() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.ABSENCE).count());
            stats.put("retardsAujourdhui", mesAbsences.stream().filter(a -> aujourdhui.equals(a.getDate())
                    && a.getType() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.LATE).count());
            stats.put("nonJustifiees", mesAbsences.stream().filter(a -> a.getStatut() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus.UNJUSTIFIED).count());
            stats.put("enAttente", mesAbsences.stream().filter(a -> a.getStatut() == mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus.PENDING).count());
            model.addAttribute("absencesRecentes", absencesRecentes);

            // Récupérer les statistiques (aujourd'hui / status)
            model.addAttribute("absencesAujourdhui", stats.getOrDefault("absencesAujourdhui", 0L));
            model.addAttribute("retardsAujourdhui", stats.getOrDefault("retardsAujourdhui", 0L));
            model.addAttribute("nonJustifiees", stats.getOrDefault("nonJustifiees", 0L));
            model.addAttribute("enAttente", stats.getOrDefault("enAttente", 0L));

            // Calcul des présents aujourd'hui (approximation globale)
            int totalEleves = classes.stream()
                    .mapToInt(c -> eleveService.getElevesByClasse(c.getId()).size())
                    .sum();
            long absencesJour = (long) stats.getOrDefault("absencesAujourdhui", 0L);
            long retardsJour = (long) stats.getOrDefault("retardsAujourdhui", 0L);
            long presentsAujourdhui = Math.max(0L, (long) totalEleves - absencesJour - retardsJour);
            model.addAttribute("presentsAujourdhui", presentsAujourdhui);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de la gestion des absences: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("classes", List.of());
            model.addAttribute("absencesRecentes", List.of());
            model.addAttribute("absencesAujourdhui", 0);
            model.addAttribute("retardsAujourdhui", 0);
            model.addAttribute("nonJustifiees", 0);
            model.addAttribute("enAttente", 0);
            model.addAttribute("presentsAujourdhui", 0);
        }

        return "enseignant/absences";
    }

    @GetMapping("/appel")
    public String appel(Model model, Principal principal, @RequestParam(name = "cours", required = false) Long coursChoisi) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Récupérer les classes de l'enseignant
            var classes = classeService.getClassesByEnseignant(enseignant.getId());
            model.addAttribute("classes", classes);

            // Récupérer les cours de l'enseignant pour la sélection d'heure
            var cours = coursService.getCoursByEnseignant(enseignant.getId());
            model.addAttribute("cours", cours);

            // Cours présélectionné : celui demandé, sinon le cours en cours ou le prochain de la journée
            Long choisi = coursChoisi;
            if (choisi == null) {
                var maintenant = java.time.LocalTime.now();
                choisi = cours.stream()
                        .filter(c -> c.getJour() == java.time.LocalDate.now().getDayOfWeek() && c.getHeureDebut() != null)
                        .filter(c -> maintenant.isBefore(c.getHeureDebut().plusMinutes(c.getDureeEnMinutes())))
                        .min(java.util.Comparator.comparing(CoursDTO::getHeureDebut))
                        .map(CoursDTO::getId).orElse(null);
            }
            model.addAttribute("coursChoisi", choisi);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de la page d'appel: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("classes", List.of());
            model.addAttribute("cours", List.of());
        }

        return "enseignant/appel";
    }

    @GetMapping("/emploi-du-temps")
    public String emploiDuTemps(Model model, Principal principal) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Récupérer les cours de l'enseignant
            var cours = coursService.getCoursByEnseignant(enseignant.getId());
            model.addAttribute("cours", cours);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'emploi du temps: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("cours", List.of());
        }

        return "enseignant/emploi-du-temps";
    }

    @GetMapping("/classe/{id}/eleves")
    @ResponseBody
    public ResponseEntity<List<Object>> elevesDeLaClasse(@PathVariable Long id, Principal principal) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());

            // Récupérer la classe spécifique
            var classe = classeService.getClasseById(id);

            // Récupérer les élèves de cette classe
            var eleves = eleveService.getElevesByClasse(id);

            // Convertir en format JSON simple
            List<Object> elevesJson = eleves.stream()
                .map(eleve -> Map.of(
                    "id", eleve.getId(),
                    "nom", eleve.getNom(),
                    "prenom", eleve.getPrenom(),
                    "email", eleve.getEmail() != null ? eleve.getEmail() : "",
                    "photo", java.util.Objects.requireNonNullElse(
                            mon_etab.ci.projet_mon_etab_v11.service.PhotoService.url(eleve.getPhotoPath()), "")
                ))
                .collect(Collectors.toList());

            return ResponseEntity.ok(elevesJson);

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(List.of());
        }
    }

    @GetMapping("/profil")
    public String profil(Model model, Principal principal) {
        try {
            // Récupérer l'enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // Calculer les statistiques professionnelles
            if (enseignant != null) {
                // Récupérer les classes enseignées
                var classes = classeService.getClassesByEnseignant(enseignant.getId());
                model.addAttribute("nbClasses", classes.size());

                // Calculer le nombre total d'élèves
                int totalEleves = classes.stream()
                    .mapToInt(classe -> eleveService.getElevesByClasse(classe.getId()).size())
                    .sum();
                model.addAttribute("totalEleves", totalEleves);

                // Récupérer les cours enseignés
                var cours = coursService.getCoursByEnseignant(enseignant.getId());
                model.addAttribute("nbCours", cours.size());

                // Récupérer les matières enseignées (uniques)
                var matieres = cours.stream()
                    .map(c -> c.getMatiere().getNom())
                    .distinct()
                    .toList();
                model.addAttribute("matieres", matieres);
                model.addAttribute("nbMatieres", matieres.size());

                // Statistiques des évaluations
                var evaluationsAnnoncees = evaluationService.getEvaluationsAnnoncees(enseignant.getId());
                var evaluationsTerminees = evaluationService.getEvaluationsTerminees(enseignant.getId());
                model.addAttribute("nbEvaluationsAnnoncees", evaluationsAnnoncees.size());
                model.addAttribute("nbEvaluationsTerminees", evaluationsTerminees.size());

                // Générer un identifiant enseignant
                String identifiantEnseignant = String.format("ENS%05d", enseignant.getId());
                model.addAttribute("identifiantEnseignant", identifiantEnseignant);

                // Année scolaire actuelle
                model.addAttribute("anneeScolaire", calendrier.getLibelleAnnee());
            }

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement du profil: " + e.getMessage());
            model.addAttribute("enseignant", null);
            model.addAttribute("nbClasses", 0);
            model.addAttribute("totalEleves", 0);
            model.addAttribute("nbCours", 0);
            model.addAttribute("matieres", List.of());
            model.addAttribute("nbMatieres", 0);
            model.addAttribute("nbEvaluationsAnnoncees", 0);
            model.addAttribute("nbEvaluationsTerminees", 0);
            model.addAttribute("identifiantEnseignant", "ENS00000");
            model.addAttribute("anneeScolaire", calendrier.getLibelleAnnee());
        }

        return "enseignant/profil";
    }

    // ========== EVALUATION WORKFLOW ENDPOINTS ==========

    @PostMapping("/evaluations/annoncer")
    public String annoncerEvaluation(@ModelAttribute EvaluationDTO evaluationDTO,
                                   @RequestParam("classeId") Long classeId,
                                   @RequestParam("matiereId") Long matiereId,
                                   Principal principal,
                                   RedirectAttributes redirectAttributes) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            evaluationDTO.setEnseignantId(enseignant.getId());

            // Récupérer et définir la classe
            var classe = classeService.getClasseById(classeId);
            evaluationDTO.setClasse(classe);

            // Récupérer et définir la matière
            var matiere = matiereService.getMatiereById(matiereId);
            evaluationDTO.setMatiere(matiere);

            var evaluation = evaluationService.annoncerEvaluation(evaluationDTO);
            redirectAttributes.addFlashAttribute("success",
                "Évaluation annoncée avec succès ! Les élèves peuvent maintenant la voir dans leur emploi du temps.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error",
                "Erreur lors de l'annonce de l'évaluation: " + e.getMessage());
        }

        return "redirect:/enseignant/notes";
    }

    @GetMapping("/evaluations/{id}/notes")
    @ResponseBody
    public ResponseEntity<List<Object>> getNotesEvaluation(@PathVariable Long id, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var notes = evaluationService.getNotesEvaluation(id, enseignant.getId());
            return ResponseEntity.ok(notes);

        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/evaluations/{id}/notes/sauvegarder")
    @ResponseBody
    public ResponseEntity<String> sauvegarderNotes(@PathVariable Long id,
                                                 @RequestBody List<Object> notes,
                                                 Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            evaluationService.sauvegarderNotes(id, notes, enseignant.getId());
            return ResponseEntity.ok("Notes sauvegardées avec succès");

        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Erreur: " + e.getMessage());
        }
    }

    @PostMapping("/evaluations/{id}/valider")
    @ResponseBody
    public ResponseEntity<String> validerEvaluation(@PathVariable Long id, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            evaluationService.validerEvaluation(id, enseignant.getId());
            return ResponseEntity.ok("Évaluation validée avec succès");

        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Erreur: " + e.getMessage());
        }
    }

    @DeleteMapping("/evaluations/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> supprimerEvaluation(@PathVariable Long id, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            evaluationService.supprimerEvaluation(id, enseignant.getId());
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Évaluation supprimée avec succès");

            return ResponseEntity.ok(response);


        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);

        }
    }

    // ========== APPEL ENDPOINTS ==========

    @PostMapping("/appel/faire")
    @ResponseBody
    public ResponseEntity<String> faireAppel(@RequestBody Map<String, Object> appelData, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());

            // Validation coursId obligatoire
            Object coursIdObj = appelData.get("coursId");
            if (coursIdObj == null) {
                return ResponseEntity.badRequest().body("Paramètre 'coursId' manquant");
            }
            Long coursId = Long.valueOf(coursIdObj.toString());

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> elevesAppel = (List<Map<String, Object>>) appelData.get("eleves");

            // Vérifier que le cours appartient à l'enseignant
            var cours = coursService.getCoursById(coursId);
            if (!cours.getEnseignant().getId().equals(enseignant.getId())) {
                return ResponseEntity.badRequest().body("Vous n'êtes pas autorisé à faire l'appel pour ce cours");
            }

            // Traiter chaque élève
            for (Map<String, Object> eleveData : elevesAppel) {
                Long eleveId = Long.valueOf(eleveData.get("eleveId").toString());
                String statut = eleveData.get("statut").toString();

                // Si l'élève est absent ou en retard, créer une absence
                if ("ABSENT".equals(statut) || "RETARD".equals(statut)) {
                    var absenceDTO = new mon_etab.ci.projet_mon_etab_v11.dto.AbsenceDTO();
                    absenceDTO.setEleveId(eleveId);
                    absenceDTO.setCoursId(coursId);
                    absenceDTO.setDate(java.time.LocalDate.now());

                    // Mapper les statuts aux enums corrects
                    if ("ABSENT".equals(statut)) {
                        absenceDTO.setType(mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.ABSENCE);
                    } else if ("RETARD".equals(statut)) {
                        absenceDTO.setType(mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType.LATE);
                    }
                    absenceDTO.setStatut(mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus.UNJUSTIFIED);

                    absenceService.addAbsence(absenceDTO);
                }
            }

            return ResponseEntity.ok("Appel effectué avec succès");

        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Erreur lors de l'appel: " + e.getMessage());
        }
    }

    @GetMapping("/appel/mes-cours")
    @ResponseBody
    public ResponseEntity<List<Object>> getMesCours(@RequestParam(name = "classeId", required = false) Long classeId,
                                                   Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var cours = (classeId != null)
                    ? coursService.getCoursByEnseignantAndClasse(enseignant.getId(), classeId)
                    : coursService.getCoursByEnseignant(enseignant.getId());

            List<Object> coursJson = cours.stream()
                .map(c -> Map.of(
                    "id", c.getId(),
                    "matiere", c.getMatiere().getNom(),
                    "classe", c.getClasse().getNom(),
                    "classeId", c.getClasse().getId(),
                    "jour", c.getJour() != null ? c.getJour().toString() : "",
                    "heureDebut", c.getHeureDebut() != null ? c.getHeureDebut().toString() : "",
                    "dureeEnMinutes", c.getDureeEnMinutes(),
                    "salle", c.getSalle() != null ? c.getSalle() : "",
                    "displayText", String.format("%s - %s (%s %s)",
                        c.getMatiere().getNom(),
                        c.getClasse().getNom(),
                        c.getJour() != null ? c.getJour().toString() : "",
                        c.getHeureDebut() != null ? c.getHeureDebut().toString() : "")
                ))
                .collect(Collectors.toList());

            return ResponseEntity.ok(coursJson);

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(List.of());
        }
    }

    @GetMapping("/appel/cours/{coursId}/eleves")
    @ResponseBody
    public ResponseEntity<List<Object>> getElevesDuCours(@PathVariable Long coursId, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var cours = coursService.getCoursById(coursId);

            // Vérifier que le cours appartient à l'enseignant
            if (!cours.getEnseignant().getId().equals(enseignant.getId())) {
                return ResponseEntity.badRequest().body(List.of());
            }

            // Récupérer les élèves de la classe du cours
            var eleves = eleveService.getElevesByClasse(cours.getClasse().getId());

            List<Object> elevesJson = eleves.stream()
                .map(eleve -> Map.of(
                    "id", eleve.getId(),
                    "nom", eleve.getNom(),
                    "prenom", eleve.getPrenom(),
                    "email", eleve.getEmail() != null ? eleve.getEmail() : "",
                    "photo", java.util.Objects.requireNonNullElse(
                            mon_etab.ci.projet_mon_etab_v11.service.PhotoService.url(eleve.getPhotoPath()), "")
                ))
                .collect(Collectors.toList());

            return ResponseEntity.ok(elevesJson);

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(List.of());
        }
    }

    // ========== AJAX ENDPOINTS FOR DYNAMIC LOADING ==========

    @GetMapping("/evaluations/a-saisir")
    @ResponseBody
    public ResponseEntity<List<EvaluationDTO>> getEvaluationsASaisir(
            @RequestParam(required = false) Long classe,
            @RequestParam(required = false) Long matiere,
            @RequestParam(required = false) String typeNote,
            Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var evaluations = evaluationService.getEvaluationsASaisirAvecFiltres(
                enseignant.getId(), classe, matiere, typeNote);
            return ResponseEntity.ok(evaluations);

        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/evaluations/mes-evaluations")
    @ResponseBody
    public ResponseEntity<List<EvaluationDTO>> getMesEvaluations(
            @RequestParam(required = false) String statut,
            @RequestParam(required = false) Long classe,
            @RequestParam(required = false) Long matiere,
            Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var evaluations = evaluationService.getMesEvaluationsAvecFiltres(
                enseignant.getId(), statut, classe, matiere);
            return ResponseEntity.ok(evaluations);

        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/evaluations/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getEvaluationStats(Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var stats = evaluationService.getEvaluationStats(enseignant.getId());
            return ResponseEntity.ok(stats);

        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }



    @GetMapping("/evaluations/{id}")
    @ResponseBody
    public ResponseEntity<EvaluationDTO> getEvaluation(@PathVariable Long id, Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            var evaluation = evaluationService.getEvaluationById(id, enseignant.getId());
            return ResponseEntity.ok(evaluation);

        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PutMapping("/evaluations/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> modifierEvaluation(@PathVariable Long id,
                                                                  @ModelAttribute EvaluationDTO evaluationDTO,
                                                                  Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            evaluationDTO.setEnseignantId(enseignant.getId());

            // Récupérer les objets classe et matière
            var classe = classeService.getClasseById(evaluationDTO.getClasseId());
            evaluationDTO.setClasse(classe);

            var matiere = matiereService.getMatiereById(evaluationDTO.getMatiereId());
            evaluationDTO.setMatiere(matiere);

            var evaluation = evaluationService.modifierEvaluation(id, evaluationDTO);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Évaluation modifiée avec succès");
            response.put("evaluation", evaluation);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    // ======== PRESENCES (calculées) ========
    @GetMapping("/absences/presents")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getPresentsAujourdHui(@RequestParam("classeId") Long classeId,
                                                             @RequestParam(value = "date", required = false) String dateStr,
                                                             Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            // Vérifier que la classe appartient aux classes de l'enseignant (optionnel selon règles métier)
            var classes = classeService.getClassesByEnseignant(enseignant.getId());
            boolean ok = classes.stream().anyMatch(c -> c.getId().equals(classeId));
            if (!ok) return ResponseEntity.badRequest().body(List.<Map<String, Object>>of());

            java.time.LocalDate date = (dateStr != null && !dateStr.isBlank())
                    ? java.time.LocalDate.parse(dateStr)
                    : java.time.LocalDate.now();

            // Élèves de la classe
            var eleves = eleveService.getElevesByClasse(classeId);
            var elevesIds = eleves.stream().map(e -> e.getId()).collect(java.util.stream.Collectors.toSet());

            // Absences/retards du jour (toutes classes), puis filtrage par classe
            var absencesJour = absenceService.getAbsencesBetweenDates(date, date);
            var absentsEtRetardsIds = absencesJour.stream()
                    .filter(a -> a.getEleve() != null && a.getEleve().getId() != null)
                    .filter(a -> elevesIds.contains(a.getEleve().getId()))
                    .map(a -> a.getEleve().getId())
                    .collect(java.util.stream.Collectors.toSet());

            // Présents = élèves de la classe qui ne sont ni absents ni en retard
            final String classeNom = classes.stream()
                    .filter(c -> c.getId().equals(classeId))
                    .findFirst()
                    .map(c -> c.getNom())
                    .orElse("");

            List<Map<String, Object>> presents = eleves.stream()
                    .filter(e -> !absentsEtRetardsIds.contains(e.getId()))
                    .map(e -> {
                        java.util.Map<String, Object> m = new java.util.HashMap<>();
                        m.put("id", e.getId());
                        m.put("nom", e.getNom());
                        m.put("prenom", e.getPrenom());
                        m.put("classe", classeNom);
                        m.put("date", date.toString());
                        m.put("type", "PRESENT");
                        return m;
                    })
                    .collect(java.util.stream.Collectors.toList());

            return ResponseEntity.ok(presents);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(List.<Map<String, Object>>of());
        }
    }


}
