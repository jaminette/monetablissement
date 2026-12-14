package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.AbsenceDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EvaluationDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.SeanceCahier;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.NatureIncident;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.BaremeService;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import mon_etab.ci.projet_mon_etab_v11.service.VieScolaireService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Espace Enseignant (Angular) : appel, absences, évaluations et notes, cahier de textes, discipline. */
@RestController
@RequestMapping("/web-api/enseignant")
@RequiredArgsConstructor
public class EnseignantTravailWebController {

    private final EnseignantRepository enseignantRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ClasseService classeService;
    private final CoursService coursService;
    private final EleveService eleveService;
    private final AbsenceService absenceService;
    private final EvaluationService evaluationService;
    private final MatiereService matiereService;
    private final VieScolaireService vie;
    private final BaremeService bareme;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}
    public record Code(String code, String libelle) {}
    public record EleveV(Long id, String prenom, String nom, String photo) {}

    // ── Appel ───────────────────────────────────────────────────────────────────────────────

    public record CoursAppel(Long id, String matiere, Long classeId, String classe, String jour, String heureDebut, String heureFin, String salle) {}
    public record PageAppel(List<CoursAppel> cours, Long coursChoisi, LocalDate aujourdhui) {}
    public record LigneAppel(Long eleveId, String statut) {}
    public record Appel(Long coursId, List<LigneAppel> eleves) {}
    public record ResultatAppel(int absents, int retards) {}

    @GetMapping("/appel")
    @Transactional(readOnly = true)
    public PageAppel appel(Principal principal) {
        Enseignant ens = moi(principal);
        var cours = coursService.getCoursByEnseignant(ens.getId());
        LocalTime maintenant = LocalTime.now();
        // Cours présélectionné : celui en cours, sinon le prochain de la journée
        Long choisi = cours.stream()
                .filter(c -> c.getJour() == LocalDate.now().getDayOfWeek() && c.getHeureDebut() != null)
                .filter(c -> maintenant.isBefore(c.getHeureDebut().plusMinutes(c.getDureeEnMinutes())))
                .min(Comparator.comparing(CoursDTO::getHeureDebut)).map(CoursDTO::getId).orElse(null);
        return new PageAppel(cours.stream().map(EnseignantTravailWebController::coursAppel).toList(), choisi, LocalDate.now());
    }

    @GetMapping("/appel/{coursId}/eleves")
    @Transactional(readOnly = true)
    public List<EleveV> elevesDuCours(@PathVariable Long coursId, Principal principal) {
        CoursDTO cours = monCours(coursId, moi(principal));
        return eleveService.getElevesByClasse(cours.getClasse().getId()).stream()
                .map(e -> new EleveV(e.getId(), e.getPrenom(), e.getNom(), PhotoService.url(e.getPhotoPath()))).toList();
    }

    @PostMapping("/appel")
    @Transactional
    public ResultatAppel faireAppel(@RequestBody Appel appel, Principal principal) {
        if (appel.coursId() == null) {
            throw new IllegalArgumentException("Choisissez le cours.");
        }
        CoursDTO cours = monCours(appel.coursId(), moi(principal));
        Set<Long> inscrits = eleveService.getElevesByClasse(cours.getClasse().getId()).stream().map(e -> e.getId()).collect(Collectors.toSet());
        int absents = 0;
        int retards = 0;
        for (LigneAppel l : appel.eleves() == null ? List.<LigneAppel>of() : appel.eleves()) {
            if (l.eleveId() == null || !inscrits.contains(l.eleveId())) {
                throw new IllegalArgumentException("Un élève de la liste n'est pas inscrit dans cette classe.");
            }
            AbsenceType type = switch (l.statut() == null ? "" : l.statut()) {
                case "ABSENT" -> AbsenceType.ABSENCE;
                case "RETARD" -> AbsenceType.LATE;
                case "PRESENT" -> null;
                default -> throw new IllegalArgumentException("Statut d'appel inconnu.");
            };
            if (type == null) {
                continue;
            }
            var a = new AbsenceDTO();
            a.setEleveId(l.eleveId());
            a.setCoursId(cours.getId());
            a.setDate(LocalDate.now());
            a.setType(type);
            a.setStatut(AbsenceStatus.UNJUSTIFIED);
            absenceService.addAbsence(a);
            if (type == AbsenceType.ABSENCE) absents++; else retards++;
        }
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Appel", nomCours(cours) + " : " + absents + " absent(s), " + retards + " retard(s)");
        return new ResultatAppel(absents, retards);
    }

    // ── Absences ────────────────────────────────────────────────────────────────────────────

    public record AbsenceV(Long id, LocalDate date, String eleve, String classe, String type, String typeLibelle, String motif, String statut, String statutLibelle) {}
    public record Absences(long presentsAujourdhui, long absentsAujourdhui, long retardsAujourdhui, long nonJustifiees, long enAttente,
                           List<String> classes, List<AbsenceV> recentes) {}

    @GetMapping("/absences")
    @Transactional(readOnly = true)
    public Absences absences(Principal principal) {
        Enseignant ens = moi(principal);
        var classes = classeService.getClassesByEnseignant(ens.getId());
        Set<Long> ids = classes.stream().map(ClasseDTO::getId).collect(Collectors.toSet());
        var miennes = absenceService.getAbsencesRecentes(500).stream()
                .filter(a -> a.getEleve() != null && a.getEleve().getClasse() != null && ids.contains(a.getEleve().getClasse().getId())).toList();
        LocalDate auj = LocalDate.now();
        long absents = miennes.stream().filter(a -> auj.equals(a.getDate()) && a.getType() == AbsenceType.ABSENCE).count();
        long retards = miennes.stream().filter(a -> auj.equals(a.getDate()) && a.getType() == AbsenceType.LATE).count();
        int total = classes.stream().mapToInt(c -> eleveService.getElevesByClasse(c.getId()).size()).sum();
        return new Absences(Math.max(0, total - absents - retards), absents, retards,
                miennes.stream().filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED).count(),
                miennes.stream().filter(a -> a.getStatut() == AbsenceStatus.PENDING).count(),
                classes.stream().map(ClasseDTO::getNom).toList(),
                miennes.stream().limit(30).map(a -> new AbsenceV(a.getId(), a.getDate(), a.getEleve().getPrenom() + " " + a.getEleve().getNom(),
                        a.getEleve().getClasse().getNom(), a.getType() != null ? a.getType().name() : null,
                        a.getType() != null ? a.getType().getDisplayName() : null, a.getMotif(),
                        a.getStatut() != null ? a.getStatut().name() : null, a.getStatut() != null ? a.getStatut().getDisplayName() : null)).toList());
    }

    // ── Évaluations et notes ────────────────────────────────────────────────────────────────

    public record EvalV(Long id, String intitule, Long classeId, String classe, String matiere, LocalDate date, Integer dureeMinutes,
                        String description, long saisies, long total) {}
    public record PageNotes(List<EvalV> aSaisir, List<EvalV> annoncees, List<EvalV> publiees, List<Ref> classes, List<Ref> matieres,
                            int echelle, double seuil) {}
    public record Annonce(Long classeId, Long matiereId, String intitule, LocalDate date, Integer dureeMinutes, String description) {}
    public record NoteV(Long id, Long eleveId, String prenom, String nom, String photo, String note, String statut, String appreciation) {}
    public record NoteSaisie(Long id, String note, String appreciation) {}

    @GetMapping("/evaluations")
    @Transactional(readOnly = true)
    public PageNotes evaluations(Principal principal) {
        Enseignant ens = moi(principal);
        var cours = coursService.getCoursByEnseignant(ens.getId());
        Map<Long, String> classes = new TreeMap<>();
        classeService.getClassesByEnseignant(ens.getId()).forEach(c -> classes.put(c.getId(), c.getNom()));
        cours.stream().filter(c -> c.getClasse() != null).forEach(c -> classes.putIfAbsent(c.getClasse().getId(), c.getClasse().getNom()));
        Map<Long, String> matieres = new TreeMap<>();
        ens.getMatieres().forEach(m -> matieres.put(m.getId(), m.getNom()));
        cours.stream().filter(c -> c.getMatiere() != null).forEach(c -> matieres.putIfAbsent(c.getMatiere().getId(), c.getMatiere().getNom()));
        if (matieres.isEmpty()) {
            matiereService.getAllMatieres().forEach(m -> matieres.put(m.getId(), m.getNom()));
        }
        var r = bareme.regles();
        // Les listes ne calculent pas l'avancement : on le demande pour chaque évaluation à saisir
        return new PageNotes(evaluationService.getEvaluationsASaisir(ens.getId()).stream()
                .map(e -> eval(evaluationService.getEvaluationAvecStatistiques(e.getId()))).toList(), evals(evaluationService.getEvaluationsAnnoncees(ens.getId())),
                evals(evaluationService.getEvaluationsTerminees(ens.getId())), refs(classes), refs(matieres), r.echelle(), r.seuilAdmission());
    }

    @PostMapping("/evaluations")
    @Transactional
    public EvalV annoncer(@RequestBody Annonce a, Principal principal) {
        Enseignant ens = moi(principal);
        if (a.classeId() == null || a.matiereId() == null) {
            throw new IllegalArgumentException("Choisissez la classe et la matière.");
        }
        Set<Long> mesClasses = Stream.concat(classeService.getClassesByEnseignant(ens.getId()).stream().map(ClasseDTO::getId),
                coursService.getCoursByEnseignant(ens.getId()).stream().filter(c -> c.getClasse() != null).map(c -> c.getClasse().getId()))
                .collect(Collectors.toSet());
        if (!mesClasses.contains(a.classeId())) {
            throw new IllegalArgumentException("Vous n'enseignez pas dans cette classe.");
        }
        var dto = new EvaluationDTO();
        dto.setTypeNote(a.intitule() == null ? null : a.intitule().trim());
        dto.setDateEvaluation(a.date());
        dto.setDureeMinutes(a.dureeMinutes());
        dto.setDescription(a.description() == null || a.description().isBlank() ? null : a.description().trim());
        dto.setEnseignantId(ens.getId());
        dto.setClasse(classeService.getClasseById(a.classeId()));
        dto.setMatiere(matiereService.getMatiereById(a.matiereId()));
        var ev = evaluationService.annoncerEvaluation(dto);
        journal.noter(DomaineJournal.NOTES, "Annonce d'évaluation", ev.getTypeNote() + " · " + dto.getClasse().getNom() + " · " + a.date());
        return eval(ev);
    }

    @DeleteMapping("/evaluations/{id}")
    @Transactional
    public Map<String, Boolean> annuler(@PathVariable Long id, Principal principal) {
        Enseignant ens = moi(principal);
        evaluationService.supprimerEvaluation(id, ens.getId());
        journal.noter(DomaineJournal.NOTES, "Annulation d'évaluation", "évaluation n° " + id);
        return Map.of("ok", true);
    }

    @GetMapping("/evaluations/{id}/notes")
    @Transactional(readOnly = true)
    public List<NoteV> notes(@PathVariable Long id, Principal principal) {
        return evaluationService.getNotesEvaluation(id, moi(principal).getId()).stream().map(o -> {
            var m = (Map<?, ?>) o;
            return new NoteV(((Number) m.get("id")).longValue(), ((Number) m.get("eleveId")).longValue(), Objects.toString(m.get("elevePrenom"), ""),
                    Objects.toString(m.get("eleveNom"), ""), blancNul(m.get("photo")), blancNul(m.get("note")), Objects.toString(m.get("statut"), null),
                    blancNul(m.get("appreciation")));
        }).toList();
    }

    @PutMapping("/evaluations/{id}/notes")
    @Transactional
    public Map<String, Boolean> enregistrerNotes(@PathVariable Long id, @RequestBody List<NoteSaisie> notes, Principal principal) {
        Enseignant ens = moi(principal);
        Set<Long> miennes = evaluationService.getNotesEvaluation(id, ens.getId()).stream()
                .map(o -> ((Number) ((Map<?, ?>) o).get("id")).longValue()).collect(Collectors.toSet());
        List<Object> lignes = new ArrayList<>();
        for (NoteSaisie n : notes) {
            if (n.id() == null || !miennes.contains(n.id())) {
                throw new IllegalArgumentException("Une note n'appartient pas à cette évaluation.");
            }
            Map<String, Object> l = new HashMap<>();
            l.put("id", n.id());
            l.put("note", n.note() == null ? "" : n.note().trim());
            l.put("appreciation", n.appreciation() == null ? "" : n.appreciation());
            lignes.add(l);
        }
        try {
            evaluationService.sauvegarderNotes(id, lignes, ens.getId());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Une note n'est pas un nombre.");
        }
        return Map.of("ok", true);
    }

    @PostMapping("/evaluations/{id}/publier")
    @Transactional
    public Map<String, Boolean> publier(@PathVariable Long id, Principal principal) {
        Enseignant ens = moi(principal);
        evaluationService.validerEvaluation(id, ens.getId());
        journal.noter(DomaineJournal.NOTES, "Publication de notes", "évaluation n° " + id);
        return Map.of("ok", true);
    }

    // ── Cahier de textes ────────────────────────────────────────────────────────────────────

    public record EnseignementV(String cle, Long classeId, String classe, Long matiereId, String matiere) {}
    public record SeanceV(Long id, String cle, LocalDate date, String classe, String matiere, String contenu, String travail, LocalDate pourLe) {}
    public record PageCahier(List<EnseignementV> enseignements, List<SeanceV> seances, LocalDate aujourdhui) {}
    public record SaisieSeance(String enseignement, LocalDate date, String contenu, String travail, LocalDate pourLe) {}

    @GetMapping("/cahier")
    @Transactional(readOnly = true)
    public PageCahier cahier(Principal principal) {
        Enseignant ens = moi(principal);
        return new PageCahier(vie.enseignements(ens).stream().map(e -> new EnseignementV(e.cle(), e.classeId(), e.classe(), e.matiereId(), e.matiere())).toList(),
                vie.seancesEnseignant(ens).stream().map(EnseignantTravailWebController::seance).toList(), LocalDate.now());
    }

    @PostMapping("/cahier")
    @Transactional
    public PageCahier ajouterSeance(@RequestBody SaisieSeance s, Principal principal) {
        return enregistrerSeance(null, s, principal);
    }

    @PutMapping("/cahier/{id}")
    @Transactional
    public PageCahier modifierSeance(@PathVariable Long id, @RequestBody SaisieSeance s, Principal principal) {
        return enregistrerSeance(id, s, principal);
    }

    @DeleteMapping("/cahier/{id}")
    @Transactional
    public PageCahier supprimerSeance(@PathVariable Long id, Principal principal) {
        Enseignant ens = moi(principal);
        vie.supprimerSeance(ens, id);
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Cahier de textes : séance supprimée", "séance n° " + id);
        return cahier(principal);
    }

    private PageCahier enregistrerSeance(Long id, SaisieSeance s, Principal principal) {
        Enseignant ens = moi(principal);
        String[] cm = s.enseignement() == null ? new String[0] : s.enseignement().split(":");
        if (cm.length != 2) {
            throw new IllegalArgumentException("Choisissez la classe et la matière.");
        }
        if (s.date() == null) {
            throw new IllegalArgumentException("Indiquez la date de la séance.");
        }
        long classeId;
        long matiereId;
        try {
            classeId = Long.parseLong(cm[0]);
            matiereId = Long.parseLong(cm[1]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Choisissez la classe et la matière.");
        }
        var seance = vie.enregistrerSeance(ens, id, classeId, matiereId, s.date(), s.contenu(), s.travail(), s.pourLe());
        journal.noter(DomaineJournal.VIE_SCOLAIRE, id == null ? "Cahier de textes : séance ajoutée" : "Cahier de textes : séance modifiée",
                (seance.getClasse() != null ? seance.getClasse().getNom() : "") + " · " + s.date());
        return cahier(principal);
    }

    // ── Discipline ──────────────────────────────────────────────────────────────────────────

    public record EleveCourt(Long id, String nom, String classe) {}
    public record PageDiscipline(List<VieScolaireWebController.IncidentV> incidents, List<EleveCourt> eleves, List<Code> natures, LocalDate aujourdhui) {}
    public record Signalement(Long eleveId, String nature, String description, LocalDate date) {}

    @GetMapping("/discipline")
    @Transactional(readOnly = true)
    public PageDiscipline discipline(Principal principal) {
        Enseignant ens = moi(principal);
        return new PageDiscipline(utilisateurRepository.findByEmail(principal.getName()).map(u -> vie.signalesPar(u.getId())).orElse(List.of()).stream().map(VieScolaireWebController::incident).toList(),
                mesEleves(ens).stream().map(e -> new EleveCourt(e.getId(), e.getNom() + " " + e.getPrenom(), e.getClasse().getNom())).toList(),
                Arrays.stream(NatureIncident.values()).map(n -> new Code(n.name(), n.getLibelle())).toList(), LocalDate.now());
    }

    @PostMapping("/discipline")
    @Transactional
    public PageDiscipline signaler(@RequestBody Signalement s, Principal principal) {
        Enseignant ens = moi(principal);
        if (s.eleveId() == null) {
            throw new IllegalArgumentException("Choisissez l'élève.");
        }
        NatureIncident nature;
        try {
            nature = NatureIncident.valueOf(s.nature() == null ? "" : s.nature());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Précisez la nature de l'incident.");
        }
        Set<Long> autorises = mesEleves(ens).stream().map(Eleve::getId).collect(Collectors.toSet());
        var i = vie.signaler(s.eleveId(), s.date(), nature, s.description(), utilisateurRepository.findByEmail(principal.getName()).orElse(null), autorises);
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Incident signalé", nature.getLibelle() + " · " + i.getEleve().getPrenom() + " " + i.getEleve().getNom());
        return discipline(principal);
    }

    // ── Outils ──────────────────────────────────────────────────────────────────────────────

    private Enseignant moi(Principal principal) {
        return enseignantRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux enseignants."));
    }

    private CoursDTO monCours(Long coursId, Enseignant ens) {
        CoursDTO c = coursService.getCoursById(coursId);
        if (c == null || c.getEnseignant() == null || !ens.getId().equals(c.getEnseignant().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce cours ne vous est pas attribué.");
        }
        if (c.getClasse() == null) {
            throw new IllegalStateException("Ce cours n'a pas de classe.");
        }
        return c;
    }

    private List<Eleve> mesEleves(Enseignant ens) {
        return vie.enseignements(ens).stream().map(VieScolaireService.Enseignement::classeId).distinct()
                .flatMap(id -> classeRepository.findById(id).stream()).flatMap(c -> eleveRepository.findByClasse(c).stream())
                .sorted(Comparator.comparing((Eleve e) -> e.getClasse().getNom(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static String hhmm(LocalTime t) {
        return t == null ? null : t.toString().substring(0, 5);
    }

    private static CoursAppel coursAppel(CoursDTO c) {
        return new CoursAppel(c.getId(), c.getMatiere() != null ? c.getMatiere().getNom() : "Cours", c.getClasse() != null ? c.getClasse().getId() : null,
                c.getClasse() != null ? c.getClasse().getNom() : null, c.getJour() != null ? c.getJour().name() : null, hhmm(c.getHeureDebut()),
                c.getHeureDebut() != null ? hhmm(c.getHeureDebut().plusMinutes(c.getDureeEnMinutes())) : null, c.getSalle());
    }

    private static String nomCours(CoursDTO c) {
        return (c.getMatiere() != null ? c.getMatiere().getNom() : "Cours") + " · " + c.getClasse().getNom();
    }

    private static List<EvalV> evals(List<EvaluationDTO> l) {
        return l.stream().map(EnseignantTravailWebController::eval).toList();
    }

    private static EvalV eval(EvaluationDTO e) {
        return new EvalV(e.getId(), e.getTypeNote(), e.getClasse() != null ? e.getClasse().getId() : null, e.getClasse() != null ? e.getClasse().getNom() : null,
                e.getMatiere() != null ? e.getMatiere().getNom() : null, e.getDateEvaluation(), e.getDureeMinutes(), e.getDescription(),
                e.getNbNotesSaisies(), e.getNbNotesASaisir()); // nbNotesASaisir = effectif de la classe
    }

    private static List<Ref> refs(Map<Long, String> m) {
        return m.entrySet().stream().map(x -> new Ref(x.getKey(), x.getValue())).sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static SeanceV seance(SeanceCahier s) {
        return new SeanceV(s.getId(), s.getClasse().getId() + ":" + s.getMatiere().getId(), s.getDate(), s.getClasse().getNom(), s.getMatiere().getNom(),
                s.getContenu(), s.getTravail(), s.getPourLe());
    }

    private static String blancNul(Object o) {
        String s = o == null ? null : o.toString();
        return s == null || s.isBlank() ? null : s;
    }
}
