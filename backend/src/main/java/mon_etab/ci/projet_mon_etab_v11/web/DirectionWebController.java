package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Espace Direction de l'application Angular : tableau de bord, élèves, journal. */
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class DirectionWebController {

    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final ParentRepository parentRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final CoursRepository coursRepository;
    private final FiliereRepository filiereRepository;
    private final ParametresService parametres;
    private final EspaceService espaces;
    private final JournalService journal;
    private final NoteRepository noteRepository;
    private final AbsenceRepository absenceRepository;

    public record Etape(String titre, String lien, boolean fait) {}

    public record Effectif(Long id, String nom, long eleves) {}

    public record Tache(String titre, String detail, String lien, String etiquette, boolean enRetard) {}

    public record TableauDeBord(long eleves, long enseignants, long parents, long classes, List<Effectif> effectifs,
                                List<Etape> miseEnService, List<Tache> validations, List<Tache> taches) {}

    @GetMapping("/tableau-de-bord")
    public TableauDeBord tableauDeBord(Authentication auth) {
        var classes = classeRepository.findAll();
        var eleves = eleveRepository.findAll();
        Map<Long, Long> parClasse = new HashMap<>();
        eleves.stream().filter(e -> e.getClasse() != null).forEach(e -> parClasse.merge(e.getClasse().getId(), 1L, Long::sum));
        var effectifs = classes.stream().map(c -> new Effectif(c.getId(), c.getNom(), parClasse.getOrDefault(c.getId(), 0L)))
                .sorted(Comparator.comparing(Effectif::nom, String.CASE_INSENSITIVE_ORDER)).toList();
        List<Etape> etapes = new ArrayList<>();
        etapes.add(new Etape("Renseigner l'établissement", "/dirigeant/parametres", parametres.identiteRenseignee()));
        if (parametres.filieresObligatoires()) etapes.add(new Etape("Créer les filières", "/dirigeant/filieres/nouvelle", filiereRepository.count() > 0));
        etapes.add(new Etape("Créer les classes", "/dirigeant/classes/nouvelle", !classes.isEmpty()));
        etapes.add(new Etape("Créer les matières", "/dirigeant/matieres/nouvelle", matiereRepository.count() > 0));
        etapes.add(new Etape("Ajouter les enseignants", "/dirigeant/enseignants/nouveau", enseignantRepository.count() > 0));
        etapes.add(new Etape("Inscrire les " + parametres.libelleEleve().toLowerCase(Locale.FRENCH) + "s", "/dirigeant/eleves/nouveau", !eleves.isEmpty()));
        etapes.add(new Etape("Planifier les cours", "/dirigeant/cours/nouveau", coursRepository.count() > 0));
        var espace = espaces.construire(auth);
        return new TableauDeBord(eleves.size(), enseignantRepository.count(), parentRepository.count(), classes.size(), effectifs, etapes,
                espace.validations().stream().map(DirectionWebController::tache).toList(), espace.taches().stream().map(DirectionWebController::tache).toList());
    }

    private static Tache tache(EspaceService.Tache t) {
        return new Tache(t.titre(), t.detail(), t.lien(), t.etiquette(), t.enRetard());
    }

    public record Barre(String nom, double valeur) {}

    public record Statistiques(long eleves, long elevesSansClasse, long enseignants, long classes, long parents, long coursHebdo, double heuresHebdo,
                               long notes, long absences, List<Barre> parClasse, List<Barre> heuresParMatiere) {}

    @GetMapping("/statistiques")
    public Statistiques statistiques() {
        var eleves = eleveRepository.findAll();
        var classes = classeRepository.findAll();
        Map<Long, Long> parClasse = new HashMap<>();
        eleves.stream().filter(e -> e.getClasse() != null).forEach(e -> parClasse.merge(e.getClasse().getId(), 1L, Long::sum));
        var repartition = classes.stream().sorted(Comparator.comparing(c -> c.getNom(), String.CASE_INSENSITIVE_ORDER))
                .map(c -> new Barre(c.getNom(), parClasse.getOrDefault(c.getId(), 0L))).toList();
        var cours = coursRepository.findAll();
        Map<String, Double> heures = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        int minutes = 0;
        for (var c : cours) {
            minutes += c.getDureeEnMinutes();
            heures.merge(c.getMatiere() != null && c.getMatiere().getNom() != null ? c.getMatiere().getNom() : "Sans matière", c.getDureeEnMinutes() / 60.0, Double::sum);
        }
        return new Statistiques(eleves.size(), eleves.stream().filter(e -> e.getClasse() == null).count(), enseignantRepository.count(), classes.size(),
                parentRepository.count(), cours.size(), minutes / 60.0, noteRepository.count(), absenceRepository.count(), repartition,
                heures.entrySet().stream().map(e -> new Barre(e.getKey(), e.getValue())).toList());
    }

    public record LigneEleve(Long id, String matricule, String nom, String prenom, String sexe, LocalDate dateNaissance, Long classeId, String classe,
                             String parent, String telephoneParent, String email, String photo) {}

    @GetMapping("/eleves")
    public List<LigneEleve> eleves(@RequestParam(required = false) String q, @RequestParam(required = false) Long classeId) {
        String t = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return eleveRepository.findAll().stream()
                .filter(e -> classeId == null || (classeId == 0 ? e.getClasse() == null : e.getClasse() != null && e.getClasse().getId().equals(classeId)))
                .filter(e -> t.isEmpty() || contient(e.getNom(), t) || contient(e.getPrenom(), t) || contient(e.getMatricule(), t) || contient(e.getEmail(), t))
                .sorted(Comparator.comparing((Eleve e) -> e.getNom() == null ? "" : e.getNom(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(e -> e.getPrenom() == null ? "" : e.getPrenom(), String.CASE_INSENSITIVE_ORDER))
                .map(e -> new LigneEleve(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), e.getSexe(), e.getDateNaissance(),
                        e.getClasse() == null ? null : e.getClasse().getId(), e.getClasse() == null ? null : e.getClasse().getNom(),
                        e.getParent() == null ? null : e.getParent().getPrenom() + " " + e.getParent().getNom(),
                        e.getParent() == null ? null : e.getParent().getTelephone(), e.getEmail(), PhotoService.url(e.getPhotoPath())))
                .toList();
    }

    public record Option(Long id, String nom) {}

    @GetMapping("/classes")
    public List<Option> classes() {
        return classeRepository.findAll().stream().map(c -> new Option(c.getId(), c.getNom()))
                .sorted(Comparator.comparing(Option::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public record LigneJournal(LocalDateTime quand, String auteur, String nomAuteur, String domaine, String domaineLibelle, String icone,
                               String action, String detail, String ip) {}

    public record Journal(long total, List<LigneJournal> lignes, Map<String, Long> echecs24h, List<Option> domaines) {}

    @GetMapping("/journal")
    public Journal journal(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                           @RequestParam(required = false) DomaineJournal domaine, @RequestParam(required = false) String q) {
        LocalDate fin = au != null ? au : LocalDate.now();
        LocalDate debut = du != null ? du : fin.minusDays(6);
        var toutes = journal.rechercher(debut.isAfter(fin) ? fin : debut, fin, domaine, q);
        var lignes = toutes.stream().limit(500).map(j -> new LigneJournal(j.getQuand(), j.getAuteur(), j.getNomAuteur(), j.getDomaine().name(),
                j.getDomaine().getLibelle(), j.getDomaine().getIcone(), j.getAction(), j.getDetail(), j.getIp())).toList();
        Map<String, Long> echecs = new TreeMap<>();
        journal.rechercher(LocalDate.now().minusDays(1), LocalDate.now(), DomaineJournal.CONNEXION, null).stream()
                .filter(j -> "Échec de connexion".equals(j.getAction()) && j.getQuand().isAfter(LocalDateTime.now().minusHours(24)))
                .forEach(j -> echecs.merge(j.getAuteur(), 1L, Long::sum));
        List<Option> domaines = Arrays.stream(DomaineJournal.values()).map(d -> new Option((long) d.ordinal(), d.name() + "|" + d.getLibelle())).toList();
        return new Journal(toutes.size(), lignes, echecs, domaines);
    }

    private static boolean contient(String s, String t) {
        return s != null && s.toLowerCase(Locale.ROOT).contains(t);
    }
}
