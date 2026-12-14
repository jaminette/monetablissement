package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.controller.AccueilController;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EvaluationDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire;
import mon_etab.ci.projet_mon_etab_v11.service.Montants;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import mon_etab.ci.projet_mon_etab_v11.service.VacationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.CoursService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EvaluationService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/** Espace Enseignant (Angular) : tableau de bord, classes, emploi du temps, profil, vacations. */
@RestController
@RequestMapping("/web-api/enseignant")
@RequiredArgsConstructor
public class EnseignantWebController {

    private final EnseignantRepository enseignantRepository;
    private final ClasseService classeService;
    private final CoursService coursService;
    private final EvaluationService evaluationService;
    private final VacationService vacations;
    private final CalendrierScolaire calendrier;
    private final Montants montants;

    public record EleveV(Long id, String prenom, String nom, String email, String photo) {}
    public record ClasseV(Long id, String nom, String filiere, String filiereNom, String niveau, int minutesHebdo, List<EleveV> eleves) {}
    public record EvalCourte(Long id, String intitule, Long classeId, String classe, String matiere, LocalDate date, long saisies, long total) {}
    public record TableauDeBord(String prenom, LocalTime maintenant, AccueilController.Hero hero, List<CoursWebController.Cours> coursDuJour,
                                boolean aDesCours, int minutesHebdo, List<ClasseV> classes, int aSaisir, List<EvalCourte> aSaisirListe,
                                List<EvalCourte> annoncees) {}
    public record Profil(Long id, String identifiant, String prenom, String nom, String email, String telephone, String specialite,
                         LocalDate dateNaissance, String ville, String pieceIdentite, String compteBancaire, boolean compteActif,
                         String anneeScolaire, int nbClasses, int totalEleves, int nbCours, List<String> matieres,
                         int evaluationsAnnoncees, int evaluationsTerminees) {}
    public record MesVacations(boolean vacataire, String mois, String libelleMois, String devise, VieScolaireWebController.EtatV etat,
                               List<VieScolaireWebController.LigneV> lignes) {}

    @GetMapping("/tableau-de-bord")
    @Transactional(readOnly = true)
    public TableauDeBord tableauDeBord(Principal principal) {
        Enseignant ens = moi(principal);
        var cours = coursService.getCoursByEnseignant(ens.getId());
        var jour = LocalDate.now().getDayOfWeek();
        var duJour = cours.stream().filter(c -> c.getJour() == jour && c.getHeureDebut() != null)
                .sorted(Comparator.comparing(CoursDTO::getHeureDebut)).toList();
        List<EvaluationDTO> aSaisir = List.of();
        List<EvaluationDTO> annoncees = List.of();
        try {
            aSaisir = evaluationService.getEvaluationsASaisirAvecFiltres(ens.getId(), null, null, null);
            annoncees = evaluationService.getEvaluationsAnnoncees(ens.getId());
        } catch (RuntimeException ignore) {
            // indicateurs facultatifs, comme sur l'ancienne page
        }
        return new TableauDeBord(ens.getPrenom(), LocalTime.now().withNano(0), AccueilController.hero(duJour, true),
                duJour.stream().map(CoursWebController::cours).toList(), !cours.isEmpty(),
                cours.stream().mapToInt(CoursDTO::getDureeEnMinutes).sum(), classes(ens, cours), aSaisir.size(),
                aSaisir.stream().limit(4).map(ev -> evalCourte(evaluationService.getEvaluationAvecStatistiques(ev.getId()))).toList(),
                annoncees.stream().limit(3).map(EnseignantWebController::evalCourte).toList());
    }

    @GetMapping("/classes")
    @Transactional(readOnly = true)
    public List<ClasseV> classes(Principal principal) {
        Enseignant ens = moi(principal);
        return classes(ens, coursService.getCoursByEnseignant(ens.getId()));
    }

    @GetMapping("/emploi-du-temps")
    @Transactional(readOnly = true)
    public List<CoursWebController.Cours> emploiDuTemps(Principal principal) {
        return coursService.getCoursByEnseignant(moi(principal).getId()).stream().map(CoursWebController::cours).toList();
    }

    @GetMapping("/profil")
    @Transactional(readOnly = true)
    public Profil profil(Principal principal) {
        Enseignant e = moi(principal);
        var classes = classeService.getClassesByEnseignant(e.getId());
        var cours = coursService.getCoursByEnseignant(e.getId());
        int annoncees = 0;
        int terminees = 0;
        try {
            annoncees = evaluationService.getEvaluationsAnnoncees(e.getId()).size();
            terminees = evaluationService.getEvaluationsTerminees(e.getId()).size();
        } catch (RuntimeException ignore) {
            // statistiques facultatives
        }
        String piece = e.getTypeDocumentIdentite() == null ? null
                : (e.getTypeDocumentIdentite() + " " + Objects.toString(e.getNumeroDocumentIdentite(), "")).trim();
        return new Profil(e.getId(), String.format("ENS%05d", e.getId()), e.getPrenom(), e.getNom(), e.getEmail(), e.getTelephone(),
                e.getSpecialite(), e.getDateNaissance(), e.getVille(), piece, e.getCompteBancaireId(),
                Boolean.TRUE.equals(e.getCompteBancaireActif()), calendrier.getLibelleAnnee(), classes.size(),
                classes.stream().mapToInt(c -> c.getEleves() == null ? 0 : c.getEleves().size()).sum(), cours.size(),
                cours.stream().filter(c -> c.getMatiere() != null).map(c -> c.getMatiere().getNom()).distinct().sorted().toList(),
                annoncees, terminees);
    }

    @GetMapping("/vacations")
    @Transactional(readOnly = true)
    public MesVacations vacations(@RequestParam(required = false) String mois, Principal principal) {
        Enseignant e = moi(principal);
        YearMonth m;
        try {
            m = mois == null || mois.isBlank() ? YearMonth.now() : YearMonth.parse(mois);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Mois invalide.");
        }
        var etat = vacations.etat(e.getId(), m);
        var lignes = vacations.lignes(e.getId(), m).stream().map(h -> new VieScolaireWebController.LigneV(h.getId(), h.getDate(),
                h.getClasse() != null ? h.getClasse().getNom() : null, h.getMatiere() != null ? h.getMatiere().getNom() : null, h.getLibelle(),
                h.getMinutes(), h.getStatut().name(), h.getStatut().getLibelle(), h.montantAuTaux(etat.taux()))).toList();
        return new MesVacations(e.isVacataireActif(), m.toString(), VacationService.libelleMois(m), montants.devise(),
                new VieScolaireWebController.EtatV(e.getId(), e.getPrenom() + " " + e.getNom(), etat.taux(), etat.heures(), etat.minutesAValider(),
                        etat.montantAValider(), etat.montantValide(), etat.montantPaye()), lignes);
    }

    // ── Outils ──────────────────────────────────────────────────────────────────────────────

    private Enseignant moi(Principal principal) {
        return enseignantRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux enseignants."));
    }

    private List<ClasseV> classes(Enseignant ens, List<CoursDTO> cours) {
        Map<Long, Integer> minutes = cours.stream().filter(c -> c.getClasse() != null)
                .collect(Collectors.groupingBy(c -> c.getClasse().getId(), Collectors.summingInt(CoursDTO::getDureeEnMinutes)));
        return classeService.getClassesByEnseignant(ens.getId()).stream().map(c -> classe(c, minutes.getOrDefault(c.getId(), 0))).toList();
    }

    private static ClasseV classe(ClasseDTO c, int minutes) {
        var eleves = c.getEleves() == null ? List.<EleveV>of() : c.getEleves().stream()
                .sorted(Comparator.comparing((mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO x) -> Objects.toString(x.getNom(), ""), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(x -> Objects.toString(x.getPrenom(), ""), String.CASE_INSENSITIVE_ORDER))
                .map(x -> new EleveV(x.getId(), x.getPrenom(), x.getNom(), x.getEmail(), PhotoService.url(x.getPhotoPath()))).toList();
        return new ClasseV(c.getId(), c.getNom(), c.getFiliereCode() != null ? c.getFiliereCode() : c.getFiliereNom(), c.getFiliereNom(),
                c.getNiveau(), minutes, eleves);
    }

    private static EvalCourte evalCourte(EvaluationDTO ev) {
        return new EvalCourte(ev.getId(), ev.getTypeNote(), ev.getClasse() != null ? ev.getClasse().getId() : null,
                ev.getClasse() != null ? ev.getClasse().getNom() : null, ev.getMatiere() != null ? ev.getMatiere().getNom() : null,
                ev.getDateEvaluation(), ev.getNbNotesSaisies(), ev.getNbNotesASaisir()); // nbNotesASaisir = effectif de la classe
    }
}
