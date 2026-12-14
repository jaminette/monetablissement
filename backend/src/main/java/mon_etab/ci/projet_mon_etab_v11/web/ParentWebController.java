package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantLightDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ParentLightDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.RendezVousDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.RendezVousStatut;
import mon_etab.ci.projet_mon_etab_v11.repository.AbsenceRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.Montants;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AbsenceService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.CoursService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EnseignantService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.RendezVousService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Espace Parent (Angular) : suivi de chaque enfant, vie scolaire, contacts, rendez-vous, frais de scolarité, profil. */
@RestController
@RequestMapping("/web-api/parent")
@RequiredArgsConstructor
public class ParentWebController {

    private final ParentRepository parentRepository;
    private final AbsenceRepository absenceRepository;
    private final AlertRepository alertRepository;
    private final FamilleVue vue;
    private final AbsenceService absenceService;
    private final NoteService noteService;
    private final CoursService coursService;
    private final EnseignantService enseignantService;
    private final RendezVousService rendezVousService;
    private final ScolariteService scolarite;
    private final Montants montants;
    private final JournalService journal;

    public record Attente(Double montant, String devise) {}
    public record Accueil(String prenom, List<FamilleVue.EleveCourt> enfants, FamilleVue.Suivi suivi, Attente paiementEnAttente) {}
    public record Justification(String motif) {}
    public record ContactV(Long id, String prenom, String nom, String specialite, String email, List<String> enfants) {}
    public record RdvV(Long id, LocalDateTime dateHeure, String enseignant, String motif, String statut, String statutLibelle) {}
    public record PageRdv(long enAttente, long confirmes, long termines, long annules, List<RdvV> aVenir, List<RdvV> passes,
                          List<FamilleVue.EleveCourt> enfants, LocalDate aujourdhui) {}
    public record Personne(Long id, String nom) {}
    public record DemandeRdv(Long enfantId, Long enseignantId, LocalDate date, String heure, String motif) {}
    public record Compte(ScolariteWebController.Situation situation, List<ScolariteWebController.Paiement> paiements) {}
    public record Scolarite(String annee, String devise, List<Compte> comptes) {}

    @GetMapping("/tableau-de-bord")
    @Transactional(readOnly = true)
    public Accueil tableauDeBord(@RequestParam(required = false) Long enfant, Principal principal) {
        Parent p = moi(principal);
        List<Eleve> enfants = enfants(p);
        if (enfants.isEmpty()) {
            return new Accueil(p.getPrenom(), List.of(), null, null);
        }
        Eleve choisi = enfants.stream().filter(e -> e.getId().equals(enfant)).findFirst().orElse(enfants.get(0));
        Attente attente = alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.PENDING).stream()
                .filter(a -> choisi.getId().equals(a.getStudentId())).findFirst()
                .map(a -> new Attente(a.getAmount(), a.getCurrency())).orElse(null);
        return new Accueil(p.getPrenom(), enfants.stream().map(FamilleVue::court).toList(), vue.suivi(choisi, 5, 4), attente);
    }

    @GetMapping("/enfants")
    @Transactional(readOnly = true)
    public List<FamilleVue.EleveCourt> mesEnfants(Principal principal) {
        return enfants(moi(principal)).stream().map(FamilleVue::court).toList();
    }

    @GetMapping("/enfants/{id}/notes")
    @Transactional(readOnly = true)
    public FamilleVue.Bulletin notes(@PathVariable Long id, Principal principal) {
        return vue.bulletin(enfant(id, principal));
    }

    @GetMapping("/enfants/{id}/absences")
    @Transactional(readOnly = true)
    public FamilleVue.Absences absences(@PathVariable Long id, Principal principal) {
        return vue.absences(enfant(id, principal));
    }

    @GetMapping("/enfants/{id}/emploi-du-temps")
    @Transactional(readOnly = true)
    public FamilleVue.Edt emploiDuTemps(@PathVariable Long id, Principal principal) {
        return vue.edt(enfant(id, principal));
    }

    /** Le parent indique le motif d'une absence de son enfant ; elle passe en « justifiée », comme sur l'ancienne page. */
    @PostMapping("/absences/{id}/justifier")
    @Transactional
    public FamilleVue.Absences justifier(@PathVariable Long id, @RequestBody Justification j, Principal principal) {
        var absence = absenceRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Absence introuvable."));
        Eleve e = enfant(absence.getEleve().getId(), principal);
        String motif = j.motif() == null ? "" : j.motif().trim();
        if (motif.isEmpty()) {
            throw new IllegalArgumentException("Indiquez le motif de l'absence.");
        }
        if (motif.length() > 250) {
            throw new IllegalArgumentException("Le motif ne doit pas dépasser 250 caractères.");
        }
        if (absence.getStatut() == AbsenceStatus.JUSTIFIED) {
            throw new IllegalStateException("Cette absence est déjà justifiée.");
        }
        absenceService.modifierAbsence(id, AbsenceStatus.JUSTIFIED.name(), motif);
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Absence justifiée par le parent", e.getPrenom() + " " + e.getNom() + " · " + absence.getDate());
        return vue.absences(e);
    }

    @GetMapping("/vie-scolaire")
    @Transactional(readOnly = true)
    public List<FamilleVue.VieScolaire> vieScolaire(Principal principal) {
        return enfants(moi(principal)).stream().map(vue::vieScolaire).toList();
    }

    /** Enseignants des classes des enfants ; à défaut, tous les enseignants (comme l'ancienne page). */
    @GetMapping("/contacts")
    @Transactional(readOnly = true)
    public List<ContactV> contacts(Principal principal) {
        Map<Long, ContactV> parId = new LinkedHashMap<>();
        for (Eleve e : enfants(moi(principal))) {
            for (EnseignantDTO ens : enseignantsDe(e)) {
                var c = parId.computeIfAbsent(ens.getId(), k -> new ContactV(ens.getId(), ens.getPrenom(), ens.getNom(), ens.getSpecialite(), ens.getEmail(), new ArrayList<>()));
                if (!c.enfants().contains(e.getPrenom())) c.enfants().add(e.getPrenom());
            }
        }
        if (parId.isEmpty()) {
            enseignantService.getAllEnseignants().forEach(ens -> parId.put(ens.getId(),
                    new ContactV(ens.getId(), ens.getPrenom(), ens.getNom(), ens.getSpecialite(), ens.getEmail(), List.of())));
        }
        return parId.values().stream().sorted(Comparator.comparing(ContactV::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @GetMapping("/rendez-vous")
    @Transactional(readOnly = true)
    public PageRdv rendezVous(Principal principal) {
        Parent p = moi(principal);
        var tous = rendezVousService.getRendezVousByParent(p.getId());
        LocalDateTime maintenant = LocalDateTime.now();
        var aVenir = tous.stream().filter(r -> r.getDateHeure() != null && r.getDateHeure().isAfter(maintenant))
                .sorted(Comparator.comparing(RendezVousDTO::getDateHeure)).toList();
        var passes = tous.stream().filter(r -> r.getDateHeure() != null && !r.getDateHeure().isAfter(maintenant))
                .sorted(Comparator.comparing(RendezVousDTO::getDateHeure).reversed()).toList();
        return new PageRdv(
                tous.stream().filter(r -> r.getStatut() == null || r.getStatut() == RendezVousStatut.PENDING).count(),
                aVenir.stream().filter(r -> r.getStatut() == RendezVousStatut.ACCEPTED).count(),
                tous.stream().filter(r -> r.getStatut() == RendezVousStatut.COMPLETED).count(),
                tous.stream().filter(r -> r.getStatut() == RendezVousStatut.DECLINED || r.getStatut() == RendezVousStatut.CANCELLED).count(),
                aVenir.stream().map(ParentWebController::rdv).toList(), passes.stream().map(ParentWebController::rdv).toList(),
                enfants(p).stream().map(FamilleVue::court).toList(), LocalDate.now());
    }

    @GetMapping("/rendez-vous/enseignants")
    @Transactional(readOnly = true)
    public List<Personne> enseignantsPourRdv(@RequestParam Long enfant, Principal principal) {
        var l = enseignantsDe(enfant(enfant, principal));
        if (l.isEmpty()) {
            l = enseignantService.getAllEnseignants();
        }
        return l.stream().map(e -> new Personne(e.getId(), e.getPrenom() + " " + e.getNom()))
                .sorted(Comparator.comparing(Personne::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @PostMapping("/rendez-vous")
    @Transactional
    public PageRdv demanderRdv(@RequestBody DemandeRdv d, Principal principal) {
        Parent p = moi(principal);
        if (d.enfantId() == null || d.enseignantId() == null || d.date() == null || d.heure() == null) {
            throw new IllegalArgumentException("Choisissez l'enfant, l'enseignant, la date et l'heure.");
        }
        enfant(d.enfantId(), principal);
        LocalTime heure;
        try {
            heure = LocalTime.parse(d.heure());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Heure invalide.");
        }
        if (heure.isBefore(LocalTime.of(7, 30)) || heure.isAfter(LocalTime.of(18, 0))) {
            throw new IllegalArgumentException("Choisissez une heure entre 07:30 et 18:00.");
        }
        LocalDateTime quand = LocalDateTime.of(d.date(), heure);
        if (!quand.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Le rendez-vous doit être dans le futur.");
        }
        var ens = enseignantService.getEnseignantById(d.enseignantId());
        if (ens == null) {
            throw new IllegalArgumentException("Enseignant introuvable.");
        }
        String motif = d.motif() == null || d.motif().isBlank() ? null : d.motif().trim();
        if (motif != null && motif.length() > 250) {
            throw new IllegalArgumentException("Le motif ne doit pas dépasser 250 caractères.");
        }
        rendezVousService.addRendezVous(RendezVousDTO.builder()
                .parent(ParentLightDTO.builder().id(p.getId()).nom(p.getNom()).prenom(p.getPrenom()).build())
                .enseignant(EnseignantLightDTO.builder().id(ens.getId()).nom(ens.getNom()).prenom(ens.getPrenom()).build())
                .dateHeure(quand).motif(motif).build());
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Demande de rendez-vous", ens.getPrenom() + " " + ens.getNom() + " · " + quand);
        return rendezVous(principal);
    }

    @GetMapping("/scolarite")
    @Transactional(readOnly = true)
    public Scolarite scolarite(Principal principal) {
        return new Scolarite(scolarite.annee().getLibelle(), montants.devise(), enfants(moi(principal)).stream()
                .map(e -> new Compte(ScolariteWebController.situation(scolarite.situation(e.getId())),
                        scolarite.paiements(e.getId()).stream().map(ScolariteWebController::paiement).toList())).toList());
    }

    @GetMapping("/profil")
    @Transactional(readOnly = true)
    public EleveWebController.FicheProfil profil(Principal principal) {
        Parent p = moi(principal);
        var enfants = enfants(p);
        long nbNotes = 0;
        long absences = 0;
        long retards = 0;
        double sommeMoyennes = 0;
        int avecNotes = 0;
        for (Eleve e : enfants) {
            var notes = noteService.getNotesByEleve(e.getId());
            nbNotes += notes.size();
            var moy = notes.stream().map(n -> n.getValeur()).filter(Objects::nonNull).mapToDouble(Double::doubleValue).average();
            if (moy.isPresent()) {
                sommeMoyennes += moy.getAsDouble();
                avecNotes++;
            }
            var a = vue.absences(e);
            absences += a.absences();
            retards += a.retards();
        }
        return new EleveWebController.FicheProfil("Parent", null, p.getPrenom(), p.getNom(), null, null,
                List.of(new EleveWebController.Indicateur("fa-children", "var(--mt-pri)", "Enfants", String.valueOf(enfants.size()), null),
                        new EleveWebController.Indicateur("fa-star-half-stroke", "#1F8F5A", "Moyenne générale",
                                avecNotes == 0 ? "—" : String.format("%.2f", sommeMoyennes / avecNotes).replace('.', ','), nbNotes + " note(s)"),
                        new EleveWebController.Indicateur("fa-user-clock", "#B42318", "Absences", String.valueOf(absences), retards + " retard(s)")),
                List.of(new EleveWebController.Champ("Adresse e-mail", p.getEmail()), new EleveWebController.Champ("Téléphone", p.getTelephone()),
                        new EleveWebController.Champ("Profession", p.getProfession()), new EleveWebController.Champ("Ville", p.getVille())),
                "Une information est inexacte ? Demandez sa correction à l'établissement.");
    }

    // ── Outils ──────────────────────────────────────────────────────────────────────────────

    private Parent moi(Principal principal) {
        return parentRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux parents."));
    }

    static List<Eleve> enfants(Parent p) {
        return p.getEnfants() == null ? List.of() : p.getEnfants().stream()
                .sorted(Comparator.comparing(Eleve::getPrenom, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList();
    }

    /** Un enfant du parent connecté ; tout autre élève est refusé. */
    private Eleve enfant(Long id, Principal principal) {
        return enfants(moi(principal)).stream().filter(e -> e.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Cet élève n'est pas rattaché à votre compte."));
    }

    private List<EnseignantDTO> enseignantsDe(Eleve e) {
        if (e.getClasse() == null) {
            return List.of();
        }
        Map<Long, EnseignantDTO> l = new LinkedHashMap<>();
        coursService.getCoursByClasse(e.getClasse().getId()).stream().filter(c -> c.getEnseignant() != null)
                .forEach(c -> l.putIfAbsent(c.getEnseignant().getId(), c.getEnseignant()));
        if (l.isEmpty()) {
            enseignantService.getEnseignantsByClasse(e.getClasse().getId()).forEach(x -> l.putIfAbsent(x.getId(), x));
        }
        return new ArrayList<>(l.values());
    }

    private static RdvV rdv(RendezVousDTO r) {
        String s = r.getStatut() != null ? r.getStatut().name() : "PENDING";
        String libelle = switch (s) {
            case "ACCEPTED" -> "Confirmé";
            case "COMPLETED" -> "Terminé";
            case "DECLINED" -> "Refusé";
            case "CANCELLED" -> "Annulé";
            default -> "En attente";
        };
        return new RdvV(r.getId(), r.getDateHeure(), r.getEnseignant() != null ? r.getEnseignant().getPrenom() + " " + r.getEnseignant().getNom() : null,
                r.getMotif(), s, libelle);
    }
}
