package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UniteEnseignementRepository;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

/** Espace Direction (Angular) : bulletins, barème et unités d'enseignement, années scolaires et passage en classe supérieure. */
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class ResultatsWebController {

    private final BulletinService bulletinService;
    private final BaremeService baremeService;
    private final AnneeScolaireService anneeService;
    private final ParametresService parametres;
    private final CalendrierScolaire calendrier;
    private final ClasseRepository classeRepository;
    private final MatiereClasseRepository matiereClasseRepository;
    private final UniteEnseignementRepository ueRepository;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}
    public record Code(String code, String libelle) {}

    // ── Bulletins ───────────────────────────────────────────────────────────────────────────

    public record PeriodeV(Long id, int ordre, String libelle, LocalDate dateDebut, LocalDate dateFin, boolean verrouillee) {}
    public record LigneBulletin(Long eleveId, String prenom, String nom, String photo, Double moyenne, Integer rang, Integer creditsAcquis,
                                Integer creditsTotal, String resultatPeriode, String mention, long absences, long retards) {}
    public record Bulletins(List<Ref> classes, List<PeriodeV> periodes, Long classeId, int periode, boolean verrouillee, int echelle,
                            double seuil, boolean afficherRang, boolean lmd, Double moyenneClasse, Double minClasse, Double maxClasse,
                            List<LigneBulletin> lignes) {}

    @GetMapping("/bulletins")
    public Bulletins bulletins(@RequestParam(required = false) Long classeId, @RequestParam(required = false) Integer periode) {
        var classes = classes();
        int p = periode != null ? periode : calendrier.getPeriodeCourante().ordre();
        if (p < 1 || p > calendrier.getNombrePeriodes()) {
            throw new IllegalArgumentException("Période inconnue.");
        }
        Trimestre t = Trimestre.values()[p - 1];
        if (classeId == null && !classes.isEmpty()) {
            classeId = classes.get(0).id();
        }
        var periodes = calendrier.getPeriodes().stream()
                .map(x -> new PeriodeV(null, x.ordre(), x.libelle(), x.debut(), x.fin(), x.verrouillee())).toList();
        var r = baremeService.regles();
        var bs = classeId != null ? bulletinService.bulletinsClasse(classeId, t) : List.<BulletinService.Bulletin>of();
        var b0 = bs.isEmpty() ? null : bs.get(0);
        var info = calendrier.periode(t);
        return new Bulletins(classes, periodes, classeId, p, info != null && info.verrouillee(), r.echelle(), r.seuilAdmission(),
                b0 != null ? b0.afficherRang() : r.afficherRang(), r.lmd(),
                b0 != null ? b0.moyenneClasse() : null, b0 != null ? b0.minClasse() : null, b0 != null ? b0.maxClasse() : null,
                bs.stream().map(b -> new LigneBulletin(b.eleveId(), b.prenom(), b.nom(), PhotoService.url(b.photoPath()), b.moyenne(), b.rang(),
                        b.creditsAcquis(), b.creditsTotal(), b.resultatPeriode(), b.mention(), b.absencesJustifiees() + b.absencesNonJustifiees(),
                        b.retards())).toList());
    }

    // ── Barème ──────────────────────────────────────────────────────────────────────────────

    public record BaremeV(String systeme, String styleMention, int echelle, double seuilAdmission, double seuilMention1, double seuilMention2,
                          double seuilMention3, double seuilAvertissement, boolean afficherRang, boolean compensation, Double noteEliminatoire) {}
    public record PageBareme(BaremeV bareme, String type, BaremeV recommande, boolean personnalise, List<Code> systemes, List<Code> styles, List<Ref> classes) {}

    @GetMapping("/bareme")
    public PageBareme bareme() {
        var type = parametres.type();
        return new PageBareme(bareme(baremeService.formulaire()), type.getLibelle(), bareme(BaremeService.recommande(type)), baremeService.personnalise(),
                Arrays.stream(SystemeNotation.values()).map(s -> new Code(s.name(), s.getLibelle())).toList(),
                Arrays.stream(StyleMention.values()).map(s -> new Code(s.name(), s.getLibelle())).toList(), classes());
    }

    @PutMapping("/bareme")
    public PageBareme enregistrerBareme(@RequestBody BaremeV s) {
        SystemeNotation systeme;
        StyleMention style;
        try {
            systeme = SystemeNotation.valueOf(Objects.toString(s.systeme(), ""));
            style = StyleMention.valueOf(Objects.toString(s.styleMention(), ""));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Choisissez le calcul de la moyenne et le style des mentions.");
        }
        baremeService.enregistrer(Bareme.builder().systeme(systeme).styleMention(style).echelle(s.echelle()).seuilAdmission(s.seuilAdmission())
                .seuilMention1(s.seuilMention1()).seuilMention2(s.seuilMention2()).seuilMention3(s.seuilMention3())
                .seuilAvertissement(s.seuilAvertissement()).afficherRang(s.afficherRang()).compensation(s.compensation())
                .noteEliminatoire(s.noteEliminatoire()).build());
        journal.noter(DomaineJournal.PARAMETRES, "Barème modifié", systeme.getLibelle() + " · notes sur " + s.echelle() + " · admission à " + s.seuilAdmission());
        return bareme();
    }

    @PostMapping("/bareme/retablir")
    public PageBareme retablirBareme() {
        baremeService.retablir();
        journal.noter(DomaineJournal.PARAMETRES, "Barème rétabli", "Barème recommandé pour " + parametres.type().getLibelle());
        return bareme();
    }

    // ── Unités d'enseignement (LMD) ─────────────────────────────────────────────────────────

    public record Ue(Long id, String code, String intitule, int credits, Integer periode) {}
    public record MatiereUe(Long id, String matiere, Double coefficient, Long ueId) {}
    public record PageUes(Ref classe, boolean lmd, List<Ue> ues, List<MatiereUe> matieres, List<PeriodeV> periodes) {}
    public record SaisieUe(String code, String intitule, Integer credits, Integer periode) {}

    @GetMapping("/ues/classes/{id}")
    @Transactional(readOnly = true)
    public PageUes ues(@PathVariable Long id) {
        Classe c = classe(id);
        return new PageUes(new Ref(c.getId(), c.getNom()), baremeService.regles().lmd(),
                ueRepository.findByClasseIdOrderByPeriodeAscCodeAsc(id).stream().map(ResultatsWebController::ue).toList(),
                matiereClasseRepository.findByClasse(c).stream()
                        .sorted(Comparator.comparing(mc -> mc.getMatiere().getNom(), String.CASE_INSENSITIVE_ORDER))
                        .map(mc -> new MatiereUe(mc.getId(), mc.getMatiere().getNom(), mc.getCoefficient(), mc.getUe() != null ? mc.getUe().getId() : null)).toList(),
                calendrier.getPeriodes().stream().map(x -> new PeriodeV(null, x.ordre(), x.libelle(), x.debut(), x.fin(), x.verrouillee())).toList());
    }

    @PostMapping("/ues/classes/{id}")
    public Ue creerUe(@PathVariable Long id, @RequestBody SaisieUe s) {
        Classe c = classe(id);
        String cd = s.code() == null ? "" : s.code().trim().toUpperCase(Locale.FRENCH);
        if (cd.isEmpty() || s.intitule() == null || s.intitule().isBlank()) {
            throw new IllegalArgumentException("Le code et l'intitulé sont obligatoires.");
        }
        if (s.credits() == null || s.credits() < 1 || s.credits() > 60) {
            throw new IllegalArgumentException("Une UE vaut entre 1 et 60 crédits.");
        }
        if (s.periode() != null && (s.periode() < 1 || s.periode() > calendrier.getNombrePeriodes())) {
            throw new IllegalArgumentException("Période inconnue.");
        }
        if (ueRepository.existsByClasseIdAndCodeIgnoreCase(id, cd)) {
            throw new IllegalArgumentException("Le code " + cd + " existe déjà dans cette classe.");
        }
        var u = ueRepository.save(UniteEnseignement.builder().classe(c).code(cd).intitule(s.intitule().trim()).credits(s.credits()).periode(s.periode()).build());
        journal.noter(DomaineJournal.PARAMETRES, "Unités d'enseignement", "UE " + cd + " créée en " + c.getNom() + " (" + s.credits() + " crédits)");
        return ue(u);
    }

    /** Rattache les matières de la classe à ses UE : identifiant de la matière de classe → UE (null : aucune). */
    @PutMapping("/ues/classes/{id}/affectations")
    @Transactional
    public PageUes affecter(@PathVariable Long id, @RequestBody Map<Long, Long> affectations) {
        Classe c = classe(id);
        Map<Long, UniteEnseignement> ues = new HashMap<>();
        ueRepository.findByClasseIdOrderByPeriodeAscCodeAsc(id).forEach(u -> ues.put(u.getId(), u));
        for (MatiereClasse mc : matiereClasseRepository.findByClasse(c)) {
            if (!affectations.containsKey(mc.getId())) {
                continue;
            }
            Long ueId = affectations.get(mc.getId());
            if (ueId != null && !ues.containsKey(ueId)) {
                throw new IllegalArgumentException("Cette UE n'appartient pas à la classe " + c.getNom() + ".");
            }
            mc.setUe(ueId == null ? null : ues.get(ueId));
            matiereClasseRepository.save(mc);
        }
        journal.noter(DomaineJournal.PARAMETRES, "Unités d'enseignement", "Matières rattachées aux UE en " + c.getNom());
        return ues(id);
    }

    @DeleteMapping("/ues/{ueId}")
    @Transactional
    public void supprimerUe(@PathVariable Long ueId) {
        UniteEnseignement u = ueRepository.findById(ueId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "UE introuvable."));
        matiereClasseRepository.findByClasse(u.getClasse()).stream().filter(mc -> mc.getUe() != null && mc.getUe().getId().equals(ueId))
                .forEach(mc -> { mc.setUe(null); matiereClasseRepository.save(mc); });
        ueRepository.delete(u);
        journal.noter(DomaineJournal.PARAMETRES, "Unités d'enseignement", "UE " + u.getCode() + " supprimée en " + u.getClasse().getNom());
    }

    // ── Années scolaires ────────────────────────────────────────────────────────────────────

    public record AnneeV(Long id, String libelle, LocalDate dateDebut, LocalDate dateFin, String statut, String statutLibelle, String decoupage,
                         String decoupageLibelle, List<PeriodeV> periodes) {}
    public record EtatClasse(Long id, String nom, long eleves, long decisions, boolean complete) {}
    public record Proposition(String libelle, LocalDate dateDebut, LocalDate dateFin, String decoupage) {}
    public record PageAnnees(AnneeV courante, AnneeV suivante, List<AnneeV> toutes, List<Code> decoupages, List<EtatClasse> etatPassage,
                             Proposition proposition) {}
    public record SaisieAnnee(String libelle, LocalDate dateDebut, LocalDate dateFin, String decoupage, List<LocalDate> periodesDebut,
                              List<LocalDate> periodesFin) {}
    public record Verrou(Boolean verrou) {}

    @GetMapping("/annees")
    public PageAnnees annees() {
        var courante = anneeService.courante().orElse(null);
        var suivante = anneeService.suivante().orElse(null);
        Proposition prop = null;
        if (suivante == null && courante != null) {
            int r = courante.getDateDebut().getYear() + 1;
            prop = new Proposition(r + "-" + (r + 1), courante.getDateDebut().plusYears(1), courante.getDateFin().plusYears(1), courante.getDecoupage().name());
        }
        return new PageAnnees(annee(courante), annee(suivante), anneeService.toutes().stream().map(ResultatsWebController::annee).toList(),
                Arrays.stream(DecoupageAnnee.values()).map(d -> new Code(d.name(), d.getLibelle() + " (" + d.getNombre() + ")")).toList(),
                anneeService.etatPassage().stream().map(e -> new EtatClasse(e.id(), e.nom(), e.eleves(), e.decisions(), e.complete())).toList(), prop);
    }

    @PostMapping("/annees")
    public PageAnnees preparer(@RequestBody SaisieAnnee s) {
        String lib = s.libelle() == null ? "" : s.libelle().trim();
        if (!lib.matches("\\d{4}-\\d{4}")) {
            throw new IllegalArgumentException("Le libellé de l'année doit avoir la forme 2027-2028.");
        }
        if (s.dateDebut() == null || s.dateFin() == null) {
            throw new IllegalArgumentException("Indiquez la rentrée et la fin d'année.");
        }
        anneeService.preparer(lib, s.dateDebut(), s.dateFin(), decoupage(s.decoupage()));
        journal.noter(DomaineJournal.SCOLARITE, "Préparation de l'année suivante", "Année " + lib + " préparée (" + s.dateDebut() + " → " + s.dateFin() + ")");
        return annees();
    }

    @PutMapping("/annees/{id}")
    public PageAnnees modifierAnnee(@PathVariable Long id, @RequestBody SaisieAnnee s) {
        if (s.dateDebut() == null || s.dateFin() == null) {
            throw new IllegalArgumentException("Indiquez la rentrée et la fin d'année.");
        }
        anneeService.modifier(id, s.dateDebut(), s.dateFin(), decoupage(s.decoupage()), s.periodesDebut(), s.periodesFin());
        var a = anneeService.toutes().stream().filter(x -> x.getId().equals(id)).findFirst().orElse(null);
        journal.noter(DomaineJournal.SCOLARITE, "Modification d'une année scolaire", "Calendrier " + (a != null ? a.getLibelle() : "#" + id) + " enregistré");
        return annees();
    }

    @PostMapping("/annees/periodes/{id}/verrou")
    public PageAnnees verrou(@PathVariable Long id, @RequestBody Verrou s) {
        boolean v = Boolean.TRUE.equals(s.verrou());
        anneeService.verrouiller(id, v);
        var p = anneeService.toutes().stream().flatMap(a -> a.getPeriodes().stream()).filter(x -> x.getId().equals(id)).findFirst().orElse(null);
        journal.noter(DomaineJournal.SCOLARITE, "Verrouillage ou ouverture d'une période",
                (p != null ? p.getLibelle() + " " + p.getAnnee().getLibelle() : "Période #" + id) + (v ? " verrouillé(e)" : " rouvert(e)"));
        return annees();
    }

    @DeleteMapping("/annees/{id}")
    public PageAnnees supprimerAnnee(@PathVariable Long id) {
        var a = anneeService.toutes().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Année introuvable."));
        anneeService.supprimerPreparation(id);
        journal.noter(DomaineJournal.SCOLARITE, "Suppression d'une année", "Année en préparation " + a.getLibelle() + " supprimée");
        return annees();
    }

    @PostMapping("/annees/cloturer")
    public Map<String, Object> cloturer() {
        String ancienne = anneeService.courante().map(AnneeScolaire::getLibelle).orElse("");
        int n = anneeService.cloturer();
        String nouvelle = anneeService.courante().map(AnneeScolaire::getLibelle).orElse("");
        journal.noter(DomaineJournal.SCOLARITE, "Clôture de l'année scolaire", "Année " + ancienne + " clôturée ; " + n + " élève(s) basculé(s) dans " + nouvelle);
        return Map.of("eleves", n, "annee", nouvelle);
    }

    // ── Passage en classe supérieure ────────────────────────────────────────────────────────

    public record LignePassage(Long eleveId, String prenom, String nom, String photo, Double moyenne, Integer rang, String decision,
                               Long classeSuivanteId, boolean enregistree) {}
    public record Decision(String code, String libelle, boolean resteInscrit) {}
    public record PagePassage(Ref classe, double seuil, int echelle, Long vers, boolean suivantePreparee, boolean dejaEnregistre,
                              List<Ref> classes, List<Decision> decisions, List<LignePassage> lignes) {}
    public record SaisieDecision(Long eleveId, String decision, Long classeSuivanteId) {}

    @GetMapping("/annees/passage/{classeId}")
    public PagePassage passage(@PathVariable Long classeId, @RequestParam(required = false) Double seuil, @RequestParam(required = false) Long vers) {
        Classe c = classe(classeId);
        var r = baremeService.regles();
        double s = seuil != null ? seuil : r.seuilAdmission();
        if (s < 0 || s > r.echelle()) {
            throw new IllegalArgumentException("Le seuil doit être compris entre 0 et " + r.echelle() + ".");
        }
        var lignes = anneeService.propositions(classeId, s, vers).stream()
                .map(l -> new LignePassage(l.eleveId(), l.prenom(), l.nom(), PhotoService.url(l.photoPath()), l.moyenne(), l.rang(),
                        l.decision() != null ? l.decision().name() : null, l.classeSuivanteId(), l.enregistree())).toList();
        return new PagePassage(new Ref(c.getId(), c.getNom()), s, r.echelle(), vers, anneeService.suivante().isPresent(),
                lignes.stream().anyMatch(LignePassage::enregistree), classes(),
                Arrays.stream(DecisionFinAnnee.values()).map(d -> new Decision(d.name(), d.getLibelle(), d.isResteInscrit())).toList(), lignes);
    }

    @PutMapping("/annees/passage/{classeId}")
    public PagePassage enregistrerPassage(@PathVariable Long classeId, @RequestBody List<SaisieDecision> saisies) {
        Classe c = classe(classeId);
        Map<Long, DecisionFinAnnee> decisions = new HashMap<>();
        Map<Long, Long> suivantes = new HashMap<>();
        for (SaisieDecision d : saisies == null ? List.<SaisieDecision>of() : saisies) {
            if (d.eleveId() == null || d.decision() == null) {
                continue;
            }
            try {
                decisions.put(d.eleveId(), DecisionFinAnnee.valueOf(d.decision()));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Décision inconnue.");
            }
            if (d.classeSuivanteId() != null) {
                suivantes.put(d.eleveId(), d.classeSuivanteId());
            }
        }
        anneeService.enregistrerDecisions(classeId, decisions, suivantes);
        long admis = decisions.values().stream().filter(d -> d == DecisionFinAnnee.ADMIS).count();
        journal.noter(DomaineJournal.SCOLARITE, "Décisions de passage", c.getNom() + " : " + decisions.size() + " décision(s), dont " + admis + " admis");
        return passage(classeId, null, null);
    }

    // ── Outils ──────────────────────────────────────────────────────────────────────────────

    private static DecoupageAnnee decoupage(String code) {
        try {
            return DecoupageAnnee.valueOf(Objects.toString(code, ""));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Choisissez le découpage de l'année (trimestres ou semestres).");
        }
    }

    private Classe classe(Long id) {
        return classeRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable."));
    }

    private List<Ref> classes() {
        return classeRepository.findAll().stream().map(c -> new Ref(c.getId(), c.getNom()))
                .sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static AnneeV annee(AnneeScolaire a) {
        if (a == null) {
            return null;
        }
        return new AnneeV(a.getId(), a.getLibelle(), a.getDateDebut(), a.getDateFin(), a.getStatut().name(), a.getStatut().getLibelle(),
                a.getDecoupage().name(), a.getDecoupage().getLibelle(),
                a.getPeriodes().stream().sorted(Comparator.comparingInt(PeriodeScolaire::getOrdre))
                        .map(p -> new PeriodeV(p.getId(), p.getOrdre(), p.getLibelle(), p.getDateDebut(), p.getDateFin(), p.isVerrouillee())).toList());
    }

    private static Ue ue(UniteEnseignement u) {
        return new Ue(u.getId(), u.getCode(), u.getIntitule(), u.getCredits(), u.getPeriode());
    }

    private static BaremeV bareme(Bareme b) {
        return new BaremeV(b.getSysteme().name(), b.getStyleMention().name(), b.getEchelle(), b.getSeuilAdmission(), b.getSeuilMention1(),
                b.getSeuilMention2(), b.getSeuilMention3(), b.getSeuilAvertissement(), b.isAfficherRang(), b.isCompensation(), b.getNoteEliminatoire());
    }
}
