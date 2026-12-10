package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DecisionFinAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutAnnee;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Années scolaires : création, périodes (trimestres / semestres), verrouillage,
 * décisions de fin d'année et clôture (passage des élèves dans leur nouvelle classe).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AnneeScolaireService {

    private final AnneeScolaireRepository anneeRepository;
    private final PeriodeScolaireRepository periodeRepository;
    private final ScolariteRepository scolariteRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final ParametresService parametresService;
    private final CalendrierScolaire calendrier;
    private final BulletinService bulletinService;
    private final NotificationService notifications;

    public record LignePassage(Long eleveId, String prenom, String nom, String photoPath, Double moyenne, Integer rang,
                               DecisionFinAnnee decision, Long classeSuivanteId, boolean enregistree) {}

    public record EtatClasse(Long id, String nom, long eleves, long decisions) {
        public boolean complete() {
            return decisions >= eleves;
        }
    }

    // ── Initialisation et lecture ────────────────────────────────────────────────────────────

    /** Au démarrage : crée l'année en cours si aucune n'existe, puis charge le calendrier. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initialiser() {
        if (anneeRepository.count() == 0) {
            var defaut = CalendrierScolaire.parDefaut(LocalDate.now());
            String libelle = parametresService.get().getAnneeScolaire();
            if (libelle == null || !libelle.matches("\\d{4}-\\d{4}")) {
                libelle = defaut.libelle();
            }
            int rentree = Integer.parseInt(libelle.substring(0, 4));
            AnneeScolaire annee = nouvelle(libelle, LocalDate.of(rentree, 9, 1), LocalDate.of(rentree + 1, 8, 31), DecoupageAnnee.TRIMESTRES);
            annee.setStatut(StatutAnnee.EN_COURS);
            anneeRepository.save(annee);
            log.info("Année scolaire {} créée", libelle);
        }
        recharger();
    }

    /** Recopie l'année en cours dans le calendrier utilisé par toute l'application. */
    @Transactional(readOnly = true)
    public void recharger() {
        courante().ifPresent(a -> calendrier.definir(new CalendrierScolaire.Annee(a.getId(), a.getLibelle(), a.getDateDebut(), a.getDateFin(),
                a.getDecoupage(), a.getPeriodes().stream()
                .map(p -> new CalendrierScolaire.Periode(p.getOrdre(), p.getLibelle(), p.getDateDebut(), p.getDateFin(), p.isVerrouillee()))
                .toList())));
    }

    @Transactional(readOnly = true)
    public Optional<AnneeScolaire> courante() {
        return anneeRepository.findFirstByStatutOrderByDateDebutDesc(StatutAnnee.EN_COURS)
                .or(() -> anneeRepository.findAllByOrderByDateDebutDesc().stream().findFirst());
    }

    @Transactional(readOnly = true)
    public Optional<AnneeScolaire> suivante() {
        return anneeRepository.findFirstByStatutOrderByDateDebutDesc(StatutAnnee.EN_PREPARATION);
    }

    @Transactional(readOnly = true)
    public List<AnneeScolaire> toutes() {
        return anneeRepository.findAllByOrderByDateDebutDesc();
    }

    @Transactional(readOnly = true)
    public List<Scolarite> parcours(Long eleveId) {
        return scolariteRepository.findByEleveIdOrderByAnneeDateDebutDesc(eleveId);
    }

    // ── Préparation et réglages ──────────────────────────────────────────────────────────────

    /** Prépare l'année suivante (elle deviendra l'année en cours à la clôture de l'année actuelle). */
    @Transactional
    public AnneeScolaire preparer(String libelle, LocalDate debut, LocalDate fin, DecoupageAnnee decoupage) {
        if (suivante().isPresent()) {
            throw new IllegalStateException("Une année est déjà en préparation.");
        }
        if (libelle == null || !libelle.matches("\\d{4}-\\d{4}")) {
            throw new IllegalArgumentException("Libellé attendu au format 2027-2028.");
        }
        if (anneeRepository.existsByLibelle(libelle)) {
            throw new IllegalArgumentException("L'année " + libelle + " existe déjà.");
        }
        verifierDates(debut, fin);
        var cour = courante().orElse(null);
        if (cour != null && !debut.isAfter(cour.getDateFin().minusMonths(6))) {
            throw new IllegalArgumentException("L'année suivante doit commencer après l'année en cours.");
        }
        return anneeRepository.save(nouvelle(libelle, debut, fin, decoupage));
    }

    /** Modifie les dates de l'année et de ses périodes ; un changement de découpage recrée les périodes. */
    @Transactional
    public void modifier(Long anneeId, LocalDate debut, LocalDate fin, DecoupageAnnee decoupage,
                         List<LocalDate> debuts, List<LocalDate> fins) {
        AnneeScolaire a = anneeRepository.findById(anneeId).orElseThrow(() -> new IllegalArgumentException("Année introuvable."));
        if (a.getStatut() == StatutAnnee.CLOTUREE) {
            throw new IllegalStateException("Une année clôturée ne peut plus être modifiée.");
        }
        verifierDates(debut, fin);
        a.setDateDebut(debut);
        a.setDateFin(fin);
        if (decoupage != null && decoupage != a.getDecoupage()) {
            a.setDecoupage(decoupage);
            a.getPeriodes().clear();
            anneeRepository.saveAndFlush(a);
            a.getPeriodes().addAll(periodesParDefaut(a));
            // Les dates saisies à l'écran pour le nouveau découpage sont reprises ; sinon, dates par défaut
            if (debuts == null || fins == null || debuts.size() != a.getPeriodes().size() || fins.size() != a.getPeriodes().size()) {
                debuts = null;
            }
        }
        if (debuts != null && fins != null) {
            List<PeriodeScolaire> ps = a.getPeriodes();
            if (debuts.size() != ps.size() || fins.size() != ps.size()) {
                throw new IllegalArgumentException("Dates des périodes incomplètes.");
            }
            for (int i = 0; i < ps.size(); i++) {
                if (debuts.get(i) == null || fins.get(i) == null || fins.get(i).isBefore(debuts.get(i))) {
                    throw new IllegalArgumentException(ps.get(i).getLibelle() + " : la fin doit suivre le début.");
                }
                if (i > 0 && !debuts.get(i).isAfter(fins.get(i - 1))) {
                    throw new IllegalArgumentException(ps.get(i).getLibelle() + " doit commencer après la fin de la période précédente.");
                }
                ps.get(i).setDateDebut(debuts.get(i));
                ps.get(i).setDateFin(fins.get(i));
            }
            if (debuts.get(0).isBefore(debut) || fins.get(fins.size() - 1).isAfter(fin)) {
                throw new IllegalArgumentException("Les périodes doivent être comprises dans l'année.");
            }
        }
        anneeRepository.save(a);
        if (a.getStatut() == StatutAnnee.EN_COURS) {
            recharger();
        }
    }

    @Transactional
    public void verrouiller(Long periodeId, boolean verrou) {
        PeriodeScolaire p = periodeRepository.findById(periodeId).orElseThrow(() -> new IllegalArgumentException("Période introuvable."));
        if (p.getAnnee().getStatut() == StatutAnnee.CLOTUREE) {
            throw new IllegalStateException("L'année est clôturée.");
        }
        boolean annonce = verrou && !p.isVerrouillee() && p.getAnnee().getStatut() == StatutAnnee.EN_COURS;
        p.setVerrouillee(verrou);
        periodeRepository.save(p);
        recharger();
        if (annonce) {
            String titre = "Bulletin du " + p.getLibelle() + " disponible";
            for (Eleve e : eleveRepository.findAll()) {
                if (e.getClasse() == null) {
                    continue;
                }
                try {
                    notifications.notifierFamille(e, mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification.BULLETIN, titre,
                            "Le bulletin de " + e.getPrenom() + " (" + e.getClasse().getNom() + ") peut être consulté et téléchargé.",
                            "/parent/enfant/" + e.getId() + "/notes", "/eleve/notes", true);
                } catch (RuntimeException ex) {
                    log.warn("Notification de bulletin non envoyée : {}", ex.getMessage());
                }
            }
        }
    }

    @Transactional
    public void supprimerPreparation(Long anneeId) {
        AnneeScolaire a = anneeRepository.findById(anneeId).orElseThrow(() -> new IllegalArgumentException("Année introuvable."));
        if (a.getStatut() != StatutAnnee.EN_PREPARATION) {
            throw new IllegalStateException("Seule une année en préparation peut être supprimée.");
        }
        anneeRepository.delete(a);
    }

    // ── Fin d'année ──────────────────────────────────────────────────────────────────────────

    /** Avancement des décisions de fin d'année, classe par classe. */
    @Transactional(readOnly = true)
    public List<EtatClasse> etatPassage() {
        var annee = courante().orElse(null);
        Map<Long, Long> decisions = annee == null ? Map.of() : scolariteRepository.findByAnnee(annee).stream()
                .filter(s -> s.getDecision() != null && s.getEleve().getClasse() != null)
                .collect(Collectors.groupingBy(s -> s.getEleve().getClasse().getId(), Collectors.counting()));
        return classeRepository.findAll().stream()
                .sorted(Comparator.comparing(Classe::getNom, String.CASE_INSENSITIVE_ORDER))
                .map(c -> new EtatClasse(c.getId(), c.getNom(), eleveRepository.countByClasse(c), decisions.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    /** Moyennes annuelles, rangs et décisions (enregistrées ou proposées selon le seuil d'admission). */
    @Transactional(readOnly = true)
    public List<LignePassage> propositions(Long classeId, double seuil, Long classeAdmis) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new IllegalArgumentException("Classe introuvable."));
        var annee = courante().orElseThrow();
        List<Eleve> eleves = eleveRepository.findByClasse(classe);
        Map<Long, Double> moyennes = bulletinService.moyennesAnnuelles(classeId);
        Map<Long, Integer> rangs = rangs(moyennes);
        return eleves.stream()
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .map(e -> {
                    Double m = moyennes.get(e.getId());
                    var s = scolariteRepository.findByEleveAndAnnee(e, annee).filter(x -> x.getDecision() != null);
                    if (s.isPresent()) {
                        return new LignePassage(e.getId(), e.getPrenom(), e.getNom(), e.getPhotoPath(), m, rangs.get(e.getId()),
                                s.get().getDecision(), s.get().getClasseSuivante() != null ? s.get().getClasseSuivante().getId() : null, true);
                    }
                    boolean admis = m == null || m >= seuil;
                    return new LignePassage(e.getId(), e.getPrenom(), e.getNom(), e.getPhotoPath(), m, rangs.get(e.getId()),
                            admis ? DecisionFinAnnee.ADMIS : DecisionFinAnnee.REDOUBLE, admis ? classeAdmis : classe.getId(), false);
                })
                .toList();
    }

    /** Enregistre les décisions d'une classe (sans encore changer les élèves de classe). */
    @Transactional
    public void enregistrerDecisions(Long classeId, Map<Long, DecisionFinAnnee> decisions, Map<Long, Long> classesSuivantes) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new IllegalArgumentException("Classe introuvable."));
        var annee = courante().orElseThrow();
        if (annee.getStatut() != StatutAnnee.EN_COURS) {
            throw new IllegalStateException("Aucune année en cours.");
        }
        List<Eleve> eleves = eleveRepository.findByClasse(classe);
        Map<Long, Double> moyennes = bulletinService.moyennesAnnuelles(classeId);
        Map<Long, Integer> rangs = rangs(moyennes);
        for (Eleve e : eleves) {
            DecisionFinAnnee d = decisions.get(e.getId());
            if (d == null) {
                throw new IllegalArgumentException("Décision manquante pour " + e.getPrenom() + " " + e.getNom() + ".");
            }
            Classe suivante = null;
            if (d.isResteInscrit()) {
                Long id = classesSuivantes.get(e.getId());
                if (id == null) {
                    throw new IllegalArgumentException("Choisissez la classe de l'an prochain pour " + e.getPrenom() + " " + e.getNom() + ".");
                }
                suivante = classeRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Classe introuvable."));
            }
            Scolarite s = scolariteRepository.findByEleveAndAnnee(e, annee)
                    .orElseGet(() -> Scolarite.builder().eleve(e).annee(annee).build());
            s.setClasse(classe);
            s.setMoyenneAnnuelle(moyennes.get(e.getId()));
            s.setRang(rangs.get(e.getId()));
            s.setDecision(d);
            s.setClasseSuivante(suivante);
            scolariteRepository.save(s);
        }
    }

    /**
     * Clôture l'année en cours : applique les décisions (nouvelle classe, ou plus de classe pour les départs),
     * fige l'année et fait de l'année préparée l'année en cours.
     */
    @Transactional
    public int cloturer() {
        AnneeScolaire annee = anneeRepository.findFirstByStatutOrderByDateDebutDesc(StatutAnnee.EN_COURS)
                .orElseThrow(() -> new IllegalStateException("Aucune année en cours."));
        AnneeScolaire suivante = suivante().orElseThrow(() -> new IllegalStateException("Préparez d'abord l'année suivante."));
        List<String> incompletes = etatPassage().stream().filter(c -> !c.complete()).map(EtatClasse::nom).toList();
        if (!incompletes.isEmpty()) {
            throw new IllegalStateException("Décisions manquantes : " + String.join(", ", incompletes) + ".");
        }
        int deplaces = 0;
        for (Scolarite s : scolariteRepository.findByAnnee(annee)) {
            if (s.getDecision() == null) {
                continue;
            }
            Eleve e = s.getEleve();
            e.setClasse(s.getDecision().isResteInscrit() ? s.getClasseSuivante() : null);
            eleveRepository.save(e);
            deplaces++;
        }
        annee.setStatut(StatutAnnee.CLOTUREE);
        annee.setClotureeLe(OffsetDateTime.now());
        annee.getPeriodes().forEach(p -> p.setVerrouillee(true));
        anneeRepository.save(annee);
        suivante.setStatut(StatutAnnee.EN_COURS);
        anneeRepository.save(suivante);
        var p = parametresService.get();
        p.setAnneeScolaire(suivante.getLibelle());
        parametresService.enregistrer(p);
        anneeRepository.flush();
        recharger();
        return deplaces;
    }

    // ── Outils ───────────────────────────────────────────────────────────────────────────────

    /** Rang (ex aequo possibles) parmi les moyennes connues. */
    static Map<Long, Integer> rangs(Map<Long, Double> moyennes) {
        return BulletinService.rangs(moyennes);
    }

    private static void verifierDates(LocalDate debut, LocalDate fin) {
        if (debut == null || fin == null || !fin.isAfter(debut)) {
            throw new IllegalArgumentException("La date de fin doit suivre la date de début.");
        }
        if (fin.isAfter(debut.plusMonths(14))) {
            throw new IllegalArgumentException("Une année scolaire dure au plus 14 mois.");
        }
    }

    private AnneeScolaire nouvelle(String libelle, LocalDate debut, LocalDate fin, DecoupageAnnee decoupage) {
        AnneeScolaire a = AnneeScolaire.builder().libelle(libelle).dateDebut(debut).dateFin(fin)
                .statut(StatutAnnee.EN_PREPARATION).decoupage(decoupage != null ? decoupage : DecoupageAnnee.TRIMESTRES).build();
        a.getPeriodes().addAll(periodesParDefaut(a));
        return a;
    }

    /** Trimestres : rentrée → 31 déc., janv. → mars, avril → fin ; semestres : rentrée → 31 janv., févr. → fin. */
    static List<PeriodeScolaire> periodesParDefaut(AnneeScolaire a) {
        int r = a.getDateDebut().getYear();
        List<LocalDate[]> bornes = a.getDecoupage() == DecoupageAnnee.SEMESTRES
                ? List.of(new LocalDate[]{a.getDateDebut(), LocalDate.of(r + 1, 1, 31)},
                          new LocalDate[]{LocalDate.of(r + 1, 2, 1), a.getDateFin()})
                : List.of(new LocalDate[]{a.getDateDebut(), LocalDate.of(r, 12, 31)},
                          new LocalDate[]{LocalDate.of(r + 1, 1, 1), LocalDate.of(r + 1, 3, 31)},
                          new LocalDate[]{LocalDate.of(r + 1, 4, 1), a.getDateFin()});
        List<PeriodeScolaire> ps = new ArrayList<>();
        for (int i = 0; i < bornes.size(); i++) {
            ps.add(PeriodeScolaire.builder().annee(a).ordre(i + 1).libelle(a.getDecoupage().libellePeriode(i + 1))
                    .dateDebut(bornes.get(i)[0]).dateFin(bornes.get(i)[1]).build());
        }
        return ps;
    }
}
