package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

/** Espace Direction (Angular) : discipline, cahiers de textes, conseils de classe, vacations, personnel et accès. */
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class VieScolaireWebController {

    private final VieScolaireService vie;
    private final ConseilClasseService conseils;
    private final VacationService vacations;
    private final PersonnelService personnel;
    private final CalendrierScolaire calendrier;
    private final Montants montants;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EleveRepository eleveRepository;
    private final IncidentRepository incidentRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}
    public record Code(String code, String libelle) {}
    public record PeriodeV(int ordre, String libelle) {}

    // ── Discipline ──────────────────────────────────────────────────────────────────────────

    public record IncidentV(Long id, LocalDate date, String nature, String natureLibelle, String description, Long eleveId, String eleve, String classe,
                            String signalePar, boolean traite, String sanction, String sanctionLibelle, String detailSanction) {}
    public record EleveCourt(Long id, String nom, String classe) {}
    public record Discipline(List<IncidentV> aTraiter, List<IncidentV> recents, List<Code> natures, List<Code> sanctions, List<EleveCourt> eleves, LocalDate aujourdhui) {}
    public record Signalement(Long eleveId, String nature, String description, LocalDate date) {}
    public record Decision(String sanction, String detail) {}

    @GetMapping("/discipline")
    @Transactional(readOnly = true)
    public Discipline discipline() {
        LocalDate auj = LocalDate.now();
        return new Discipline(vie.aTraiter().stream().map(VieScolaireWebController::incident).toList(),
                vie.recents(auj.minusDays(60), auj).stream().filter(Incident::isTraite).map(VieScolaireWebController::incident).toList(),
                Arrays.stream(NatureIncident.values()).map(n -> new Code(n.name(), n.getLibelle())).toList(),
                Arrays.stream(Sanction.values()).map(s -> new Code(s.name(), s.getLibelle())).toList(),
                eleveRepository.findAll().stream().filter(e -> e.getClasse() != null)
                        .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                        .map(e -> new EleveCourt(e.getId(), e.getNom() + " " + e.getPrenom(), e.getClasse().getNom())).toList(), auj);
    }

    @PostMapping("/discipline")
    public IncidentV signaler(@RequestBody Signalement s, Principal principal) {
        if (s.eleveId() == null) {
            throw new IllegalArgumentException("Choisissez l'élève.");
        }
        var i = vie.signaler(s.eleveId(), s.date(), enumeration(NatureIncident.class, s.nature(), "Précisez la nature de l'incident."), s.description(),
                utilisateurRepository.findByEmail(principal.getName()).orElse(null), null);
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Incident signalé", i.getEleve().getPrenom() + " " + i.getEleve().getNom() + " · " + i.getNature().getLibelle());
        return incident(i);
    }

    @PostMapping("/discipline/{id}/traiter")
    public IncidentV traiter(@PathVariable Long id, @RequestBody Decision s, Principal principal) {
        Incident avant = incidentRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident introuvable."));
        if (avant.isTraite()) {
            throw new IllegalStateException("Cet incident a déjà été traité.");
        }
        Sanction sanction = enumeration(Sanction.class, s.sanction(), "Choisissez la suite donnée.");
        vie.traiter(id, sanction, s.detail(), principal.getName());
        Incident i = incidentRepository.findById(id).orElseThrow();
        journal.noter(DomaineJournal.VIE_SCOLAIRE, "Décision disciplinaire", i.getEleve().getPrenom() + " " + i.getEleve().getNom() + " · "
                + sanction.getLibelle() + (i.getDetailSanction() != null ? " (" + i.getDetailSanction() + ")" : ""));
        return incident(i);
    }

    // ── Cahiers de textes ───────────────────────────────────────────────────────────────────

    public record Seance(Long id, LocalDate date, String matiere, String enseignant, String contenu, String travail, LocalDate pourLe) {}
    public record Cahier(List<Ref> classes, Long classeId, LocalDate lundi, List<Seance> seances, List<Seance> aFaire) {}

    @GetMapping("/cahier")
    @Transactional(readOnly = true)
    public Cahier cahier(@RequestParam(required = false) Long classeId, @RequestParam(required = false) LocalDate semaine) {
        var classes = classes();
        Long id = classeId != null ? classeId : (classes.isEmpty() ? null : classes.get(0).id());
        LocalDate lundi = (semaine != null ? semaine : LocalDate.now()).with(DayOfWeek.MONDAY);
        return new Cahier(classes, id, lundi,
                id == null ? List.of() : vie.cahierClasse(id, lundi, lundi.plusDays(6)).stream().map(VieScolaireWebController::seance).toList(),
                id == null ? List.of() : vie.aFaire(id).stream().map(VieScolaireWebController::seance).toList());
    }

    // ── Conseil de classe ───────────────────────────────────────────────────────────────────

    public record LigneConseil(Long eleveId, String prenom, String nom, String photo, Double moyenne, Integer rang, long absencesNonJustifiees,
                               long retards, int incidents, String sanctions, String proposee, String distinction, String appreciation, boolean enregistree) {}
    public record Conseil(List<Ref> classes, List<PeriodeV> periodes, Long classeId, int periode, List<Code> distinctions, boolean tenu,
                          Integer effectif, Double moyenneClasse, Double min, Double max, double seuil, int taux, int auDessusDuSeuil,
                          long nbDistinctions, long nbAvertissements, List<LigneConseil> lignes) {}
    public record AvisEleve(Long eleveId, String distinction, String appreciation) {}
    public record ConseilEnregistre(int enregistres, Conseil conseil) {}

    @GetMapping("/conseil")
    public Conseil conseil(@RequestParam(required = false) Long classeId, @RequestParam(required = false) Integer periode) {
        var classes = classes();
        Long id = classeId != null ? classeId : (classes.isEmpty() ? null : classes.get(0).id());
        int p = periode(periode);
        var periodes = calendrier.getPeriodes().stream().map(x -> new PeriodeV(x.ordre(), x.libelle())).toList();
        var distinctions = Arrays.stream(Distinction.values()).map(d -> new Code(d.name(), d.getLibelle())).toList();
        if (id == null) {
            return new Conseil(classes, periodes, null, p, distinctions, false, 0, null, null, null, 0, 0, 0, 0, 0, List.of());
        }
        var c = conseils.conseil(id, Trimestre.values()[p - 1]);
        var s = c.synthese();
        return new Conseil(classes, periodes, id, p, distinctions, c.tenu(), s.effectif(), s.moyenneClasse(), s.min(), s.max(), s.seuil(), s.taux(),
                s.moyenneSuperieure10(), s.distinctions(), s.avertissements(),
                c.lignes().stream().map(l -> new LigneConseil(l.eleveId(), l.prenom(), l.nom(), PhotoService.url(l.photoPath()), l.moyenne(), l.rang(),
                        l.absencesNonJustifiees(), l.retards(), l.incidents(), l.sanctions(), l.proposee() != null ? l.proposee().name() : null,
                        l.distinction() != null ? l.distinction().name() : null, l.appreciation(), l.enregistree())).toList());
    }

    @PutMapping("/conseil")
    public ConseilEnregistre enregistrerConseil(@RequestParam Long classeId, @RequestParam int periode, @RequestBody List<AvisEleve> avis) {
        var classe = classeRepository.findById(classeId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable."));
        int p = periode(periode);
        Map<Long, Distinction> distinctions = new HashMap<>();
        Map<Long, String> appreciations = new HashMap<>();
        for (AvisEleve a : avis == null ? List.<AvisEleve>of() : avis) {
            if (a.eleveId() == null) {
                continue;
            }
            if (a.distinction() != null) {
                distinctions.put(a.eleveId(), enumeration(Distinction.class, a.distinction(), "Distinction inconnue."));
            }
            if (a.appreciation() != null) {
                if (a.appreciation().length() > 400) {
                    throw new IllegalArgumentException("Une appréciation ne peut pas dépasser 400 caractères.");
                }
                appreciations.put(a.eleveId(), a.appreciation());
            }
        }
        int n = conseils.enregistrer(classeId, Trimestre.values()[p - 1], distinctions, appreciations);
        journal.noter(DomaineJournal.SCOLARITE, "Conseil de classe", classe.getNom() + " · " + calendrier.getPeriodes().get(p - 1).libelle() + " : " + n + " élève(s)");
        return new ConseilEnregistre(n, conseil(classeId, p));
    }

    // ── Vacations ───────────────────────────────────────────────────────────────────────────

    public record EtatV(Long enseignantId, String enseignant, long taux, double heures, int minutesAValider, long montantAValider, long montantValide, long montantPaye) {}
    public record EnseignantStatut(Long id, String nom, boolean vacataire, Long taux) {}
    public record Vacations(String mois, String libelleMois, String devise, List<EtatV> etats, List<EnseignantStatut> enseignants) {}
    public record Statut(Long enseignantId, Boolean vacataire, Long taux) {}
    public record LigneV(Long id, LocalDate date, String classe, String matiere, String libelle, int minutes, String statut, String statutLibelle, long montant) {}
    public record Vacation(String mois, String libelleMois, String devise, EtatV etat, List<LigneV> lignes, List<Ref> classes, List<Ref> matieres, LocalDate aujourdhui) {}
    public record NouvelleSeance(LocalDate date, Long classeId, Long matiereId, Integer minutes, String libelle) {}
    public record Paiement(String reference) {}

    @GetMapping("/vacations")
    public Vacations vacations(@RequestParam(required = false) String mois) {
        YearMonth m = mois(mois);
        return new Vacations(m.toString(), VacationService.libelleMois(m), montants.devise(), vacations.etats(m).stream().map(VieScolaireWebController::etat).toList(),
                vacations.enseignants().stream().map(e -> new EnseignantStatut(e.getId(), e.getNom() + " " + e.getPrenom(), e.isVacataireActif(), e.getTauxHoraire())).toList());
    }

    @PostMapping("/vacations/statut")
    public Vacations statut(@RequestBody Statut s, @RequestParam(required = false) String mois) {
        if (s.enseignantId() == null) {
            throw new IllegalArgumentException("Choisissez l'enseignant.");
        }
        boolean vac = Boolean.TRUE.equals(s.vacataire());
        vacations.definirStatut(s.enseignantId(), vac, s.taux());
        var e = vacations.enseignants().stream().filter(x -> x.getId().equals(s.enseignantId())).findFirst().orElseThrow();
        journal.noter(DomaineJournal.PERSONNEL, "Statut d'un enseignant", e.getPrenom() + " " + e.getNom() + (vac ? " vacataire à " + montants.f(s.taux()) + " / h" : " permanent"));
        return vacations(mois);
    }

    @PostMapping("/vacations/relever")
    public Map<String, Object> relever(@RequestParam String mois) {
        YearMonth m = mois(mois);
        int n = vacations.generer(m);
        if (n > 0) {
            journal.noter(DomaineJournal.PERSONNEL, "Relevé des vacations", n + " séance(s) relevée(s) pour " + VacationService.libelleMois(m));
        }
        return Map.of("seances", n, "vacations", vacations(m.toString()));
    }

    @GetMapping("/vacations/{enseignantId}")
    @Transactional(readOnly = true)
    public Vacation vacation(@PathVariable Long enseignantId, @RequestParam(required = false) String mois) {
        YearMonth m = mois(mois);
        var etat = vacations.etat(enseignantId, m);
        return new Vacation(m.toString(), VacationService.libelleMois(m), montants.devise(), etat(etat),
                vacations.lignes(enseignantId, m).stream().map(h -> new LigneV(h.getId(), h.getDate(), h.getClasse() != null ? h.getClasse().getNom() : null,
                        h.getMatiere() != null ? h.getMatiere().getNom() : null, h.getLibelle(), h.getMinutes(), h.getStatut().name(), h.getStatut().getLibelle(),
                        h.montantAuTaux(etat.taux()))).toList(),
                classes(), matiereRepository.findAll().stream().map(x -> new Ref(x.getId(), x.getNom()))
                        .sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList(), LocalDate.now());
    }

    @PostMapping("/vacations/{enseignantId}/seances")
    public Vacation ajouterSeance(@PathVariable Long enseignantId, @RequestBody NouvelleSeance s) {
        if (s.minutes() == null) {
            throw new IllegalArgumentException("Indiquez la durée de la séance.");
        }
        var h = vacations.ajouter(enseignantId, s.date(), s.classeId(), s.matiereId(), s.minutes(), s.libelle());
        journal.noter(DomaineJournal.PERSONNEL, "Séance de vacation ajoutée", nom(h.getEnseignant()) + " · " + h.getDate() + " · " + h.getMinutes() + " min");
        return vacation(enseignantId, YearMonth.from(h.getDate()).toString());
    }

    @DeleteMapping("/vacations/{enseignantId}/seances/{id}")
    @Transactional
    public Vacation retirerSeance(@PathVariable Long enseignantId, @PathVariable Long id, @RequestParam String mois) {
        var h = vacations.lignes(enseignantId, mois(mois)).stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Séance introuvable pour cet enseignant ce mois-ci."));
        String detail = nom(h.getEnseignant()) + " · " + h.getDate() + " · " + h.getMinutes() + " min";
        vacations.supprimer(id);
        journal.noter(DomaineJournal.PERSONNEL, "Séance de vacation retirée", detail);
        return vacation(enseignantId, mois);
    }

    @PostMapping("/vacations/{enseignantId}/valider")
    public Vacation validerVacations(@PathVariable Long enseignantId, @RequestParam String mois, Principal principal) {
        YearMonth m = mois(mois);
        int n = vacations.valider(enseignantId, m, principal.getName());
        journal.noter(DomaineJournal.PERSONNEL, "Vacations validées", nom(enseignantId, m) + " · " + VacationService.libelleMois(m) + " : " + n + " séance(s)");
        return vacation(enseignantId, mois);
    }

    @PostMapping("/vacations/{enseignantId}/payer")
    public Vacation payerVacations(@PathVariable Long enseignantId, @RequestParam String mois, @RequestBody Paiement s) {
        YearMonth m = mois(mois);
        long montant = vacations.payer(enseignantId, m, s.reference());
        journal.noter(DomaineJournal.PERSONNEL, "Vacations payées", nom(enseignantId, m) + " · " + VacationService.libelleMois(m) + " : " + montants.f(montant)
                + (s.reference() != null && !s.reference().isBlank() ? " (réf. " + s.reference().trim() + ")" : ""));
        return vacation(enseignantId, mois);
    }

    // ── Personnel et accès ──────────────────────────────────────────────────────────────────

    public record Fonction(String code, String libelle, List<String> modulesParDefaut) {}
    public record PersonnelV(Long id, String prenom, String nom, String email, String telephone, String fonction, List<String> modules, boolean actif) {}
    public record PagePersonnel(List<PersonnelV> personnels, List<Fonction> fonctions, List<Code> modules) {}
    public record NouveauPersonnel(String prenom, String nom, String email, String telephone, String fonction, List<String> modules) {}
    public record Acces(String fonction, List<String> modules, Boolean actif) {}
    /** Mot de passe provisoire renvoyé une seule fois, jamais journalisé. */
    public record Identifiants(String nom, String email, String motDePasse, PagePersonnel page) {}

    @GetMapping("/personnel")
    public PagePersonnel personnel() {
        return new PagePersonnel(personnel.tous().stream().map(VieScolaireWebController::personnelV).toList(),
                Arrays.stream(FonctionPersonnel.values()).map(f -> new Fonction(f.name(), f.getLibelle(), f.getModulesParDefaut().stream().map(Enum::name).toList())).toList(),
                Arrays.stream(ModuleAcces.values()).map(m -> new Code(m.name(), m.getLibelle())).toList());
    }

    @PostMapping("/personnel")
    public Identifiants creerPersonnel(@RequestBody NouveauPersonnel s) {
        var c = personnel.creer(s.prenom(), s.nom(), s.email(), s.telephone(), enumeration(FonctionPersonnel.class, s.fonction(), "Choisissez la fonction."), modules(s.modules()));
        var p = c.personnel();
        journal.noter(DomaineJournal.COMPTES, "Compte du personnel créé", p.getPrenom() + " " + p.getNom() + " (" + p.getEmail() + ") · " + p.getFonction().getLibelle()
                + " · " + libelles(p.getModules()));
        return new Identifiants(p.getPrenom() + " " + p.getNom(), p.getEmail(), c.motDePasse(), personnel());
    }

    @PutMapping("/personnel/{id}")
    public PagePersonnel modifierPersonnel(@PathVariable Long id, @RequestBody Acces s) {
        var avant = personnel.tous().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membre du personnel introuvable."));
        boolean actif = Boolean.TRUE.equals(s.actif());
        personnel.modifier(id, enumeration(FonctionPersonnel.class, s.fonction(), "Choisissez la fonction."), modules(s.modules()), actif);
        journal.noter(DomaineJournal.COMPTES, "Accès du personnel modifiés", avant.getPrenom() + " " + avant.getNom() + " · " + libelles(modules(s.modules()))
                + (actif ? "" : " · compte désactivé"));
        return personnel();
    }

    @PostMapping("/personnel/{id}/mot-de-passe")
    public Identifiants reinitialiser(@PathVariable Long id) {
        var p = personnel.tous().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membre du personnel introuvable."));
        String mdp = personnel.reinitialiser(id);
        journal.noter(DomaineJournal.COMPTES, "Mot de passe provisoire recréé", p.getPrenom() + " " + p.getNom() + " (" + p.getEmail() + ")");
        return new Identifiants(p.getPrenom() + " " + p.getNom(), p.getEmail(), mdp, personnel());
    }

    // ── Outils ──────────────────────────────────────────────────────────────────────────────

    private static <E extends Enum<E>> E enumeration(Class<E> type, String code, String message) {
        try {
            return Enum.valueOf(type, Objects.toString(code, ""));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(message);
        }
    }

    private int periode(Integer periode) {
        int p = periode != null ? periode : calendrier.getPeriodeCourante().ordre();
        if (p < 1 || p > calendrier.getNombrePeriodes()) {
            throw new IllegalArgumentException("Période inconnue.");
        }
        return p;
    }

    private static YearMonth mois(String m) {
        if (m == null || m.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(m);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Mois invalide (attendu : 2026-12).");
        }
    }

    private static Set<ModuleAcces> modules(List<String> codes) {
        Set<ModuleAcces> s = EnumSet.noneOf(ModuleAcces.class);
        for (String c : codes == null ? List.<String>of() : codes) {
            s.add(enumeration(ModuleAcces.class, c, "Domaine d'accès inconnu."));
        }
        return s;
    }

    private static String libelles(Set<ModuleAcces> m) {
        return m.isEmpty() ? "aucun domaine" : String.join(", ", m.stream().map(ModuleAcces::getLibelle).toList());
    }

    private List<Ref> classes() {
        return classeRepository.findAll().stream().map(c -> new Ref(c.getId(), c.getNom()))
                .sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private String nom(Long enseignantId, YearMonth m) {
        return nom(vacations.etat(enseignantId, m).enseignant());
    }

    private static String nom(Enseignant e) {
        return e.getPrenom() + " " + e.getNom();
    }

    private static EtatV etat(VacationService.Etat e) {
        return new EtatV(e.enseignant().getId(), nom(e.enseignant()), e.taux(), e.heures(), e.minutesAValider(), e.montantAValider(), e.montantValide(), e.montantPaye());
    }

    private static PersonnelV personnelV(Personnel p) {
        return new PersonnelV(p.getId(), p.getPrenom(), p.getNom(), p.getEmail(), p.getTelephone(), p.getFonction() != null ? p.getFonction().name() : null,
                p.getModules().stream().map(Enum::name).sorted().toList(), p.isActif());
    }

    private static IncidentV incident(Incident i) {
        var e = i.getEleve();
        var par = i.getSignalePar();
        return new IncidentV(i.getId(), i.getDate(), i.getNature().name(), i.getNature().getLibelle(), i.getDescription(), e.getId(), e.getPrenom() + " " + e.getNom(),
                e.getClasse() != null ? e.getClasse().getNom() : null, par != null ? par.getPrenom() + " " + par.getNom() : null, i.isTraite(),
                i.getSanction() != null ? i.getSanction().name() : null, i.getSanction() != null ? i.getSanction().getLibelle() : null, i.getDetailSanction());
    }

    private static Seance seance(SeanceCahier s) {
        return new Seance(s.getId(), s.getDate(), s.getMatiere() != null ? s.getMatiere().getNom() : null,
                s.getEnseignant() != null ? s.getEnseignant().getPrenom() + " " + s.getEnseignant().getNom() : null, s.getContenu(), s.getTravail(), s.getPourLe());
    }
}
