package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Scolarité et encaissements : grille des frais de l'année (en tranches), remises et abonnements,
 * paiements (imputés sur les échéances les plus anciennes), annulations, situation des familles.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ScolariteService {

    private final FraisRepository fraisRepository;
    private final AjustementFraisRepository ajustementRepository;
    private final PaiementRepository paiementRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final AnneeScolaireService anneeService;
    private final NotificationService notifications;
    private final Montants montants;

    public record Tranche(String libelle, long montant, LocalDate dateLimite) {}

    public record Echeance(Long fraisId, String frais, TypeFrais type, String tranche, LocalDate dateLimite, long du, long paye) {
        public long reste() {
            return Math.max(0, du - paye);
        }

        public boolean enRetard() {
            return reste() > 0 && dateLimite.isBefore(LocalDate.now());
        }

        public String statut() {
            if (reste() == 0) return "Payée";
            if (enRetard()) return "En retard";
            return paye > 0 ? "Partielle" : "À venir";
        }
    }

    public record Situation(Long eleveId, String prenom, String nom, String photoPath, Long classeId, String classe,
                            List<Echeance> echeances, long du, long paye, long reste, long enRetard, long avance) {
        public Echeance prochaine() {
            return echeances.stream().filter(e -> e.reste() > 0).min(Comparator.comparing(Echeance::dateLimite)).orElse(null);
        }

        public boolean aJour() {
            return enRetard == 0;
        }
    }

    public record LigneClasse(Long classeId, String classe, int eleves, long du, long paye, long reste, long enRetard, int elevesEnRetard) {
        public int taux() {
            return du == 0 ? 100 : (int) Math.min(100, paye * 100 / du);
        }
    }

    public record TableauDeBord(long du, long encaisse, long reste, long enRetard, int elevesEnRetard, int eleves,
                                long encaisseAujourdhui, long encaisse30j, Map<ModePaiement, Long> parMode, List<LigneClasse> classes) {
        public int taux() {
            return du == 0 ? 0 : (int) Math.min(100, encaisse * 100 / du);
        }
    }

    // ── Grille des frais ─────────────────────────────────────────────────────────────────────

    public AnneeScolaire annee() {
        return anneeService.courante().orElseThrow(() -> new IllegalStateException("Aucune année scolaire."));
    }

    @Transactional(readOnly = true)
    public List<Frais> frais() {
        return fraisRepository.findByAnneeOrderByTypeAscLibelleAsc(annee());
    }

    @Transactional(readOnly = true)
    public Frais fraisParId(Long id) {
        return fraisRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Frais introuvable."));
    }

    /** Crée ou modifie un frais ; son montant est la somme de ses tranches. */
    @Transactional
    public Frais enregistrerFrais(Long id, String libelle, TypeFrais type, Long classeId, boolean obligatoire, List<Tranche> tranches) {
        if (libelle == null || libelle.isBlank()) {
            throw new IllegalArgumentException("Donnez un intitulé au frais.");
        }
        List<Tranche> valides = tranches == null ? List.of() : tranches.stream().filter(t -> t.montant() > 0 || t.dateLimite() != null).toList();
        if (valides.isEmpty()) {
            throw new IllegalArgumentException("Ajoutez au moins une tranche.");
        }
        for (Tranche t : valides) {
            if (t.montant() <= 0 || t.dateLimite() == null) {
                throw new IllegalArgumentException("Chaque tranche doit avoir un montant positif et une date limite.");
            }
        }
        Frais f = id != null ? fraisParId(id) : Frais.builder().annee(annee()).build();
        f.setLibelle(libelle.trim());
        f.setType(type != null ? type : TypeFrais.AUTRE);
        f.setClasse(classeId != null ? classeRepository.findById(classeId).orElseThrow(() -> new IllegalArgumentException("Classe introuvable.")) : null);
        f.setObligatoire(obligatoire);
        f.setMontant(valides.stream().mapToLong(Tranche::montant).sum());
        f.getEcheances().clear();
        if (f.getId() != null) {
            fraisRepository.saveAndFlush(f);
        }
        List<Tranche> triees = valides.stream().sorted(Comparator.comparing(Tranche::dateLimite)).toList();
        for (int i = 0; i < triees.size(); i++) {
            Tranche t = triees.get(i);
            String lib = t.libelle() != null && !t.libelle().isBlank() ? t.libelle().trim()
                    : (triees.size() == 1 ? "Paiement unique" : (i == 0 ? "1re tranche" : (i + 1) + "e tranche"));
            f.getEcheances().add(EcheanceFrais.builder().frais(f).ordre(i + 1).libelle(lib).montant(t.montant()).dateLimite(t.dateLimite()).build());
        }
        return fraisRepository.save(f);
    }

    @Transactional
    public void supprimerFrais(Long id) {
        Frais f = fraisParId(id);
        if (paiementRepository.existsByFrais(f)) {
            throw new IllegalStateException("Des paiements sont rattachés à ce frais : il ne peut plus être supprimé.");
        }
        ajustementRepository.deleteAll(ajustementRepository.findByFrais(f));
        fraisRepository.delete(f);
    }

    /** Reprend les frais de l'année précédente (dates décalées d'un an). */
    @Transactional
    public int copierAnneePrecedente() {
        AnneeScolaire cour = annee();
        if (!fraisRepository.findByAnneeOrderByTypeAscLibelleAsc(cour).isEmpty()) {
            throw new IllegalStateException("Des frais existent déjà pour " + cour.getLibelle() + ".");
        }
        AnneeScolaire prec = anneeRepository.findAllByOrderByDateDebutDesc().stream()
                .filter(a -> a.getDateDebut().isBefore(cour.getDateDebut())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Aucune année précédente."));
        long decalage = ChronoUnit.DAYS.between(prec.getDateDebut(), cour.getDateDebut());
        int n = 0;
        for (Frais ancien : fraisRepository.findByAnneeOrderByTypeAscLibelleAsc(prec)) {
            Frais f = Frais.builder().annee(cour).libelle(ancien.getLibelle()).type(ancien.getType()).montant(ancien.getMontant())
                    .classe(ancien.getClasse()).obligatoire(ancien.isObligatoire()).build();
            ancien.getEcheances().forEach(e -> f.getEcheances().add(EcheanceFrais.builder().frais(f).ordre(e.getOrdre())
                    .libelle(e.getLibelle()).montant(e.getMontant()).dateLimite(e.getDateLimite().plusDays(decalage)).build()));
            fraisRepository.save(f);
            n++;
        }
        return n;
    }

    // ── Situations ───────────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Situation situation(Long eleveId) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new IllegalArgumentException("Élève introuvable."));
        AnneeScolaire a = annee();
        return calculer(e, fraisRepository.findByAnneeOrderByTypeAscLibelleAsc(a),
                ajustementRepository.findByFraisAnnee(a).stream().filter(x -> x.getEleve().getId().equals(eleveId)).toList(),
                paiementRepository.findByEleveIdAndAnneeOrderByDatePaiementDesc(eleveId, a));
    }

    /** Situations de plusieurs élèves (données de l'année chargées une seule fois). */
    @Transactional(readOnly = true)
    public List<Situation> situations(Collection<Eleve> eleves) {
        AnneeScolaire a = annee();
        List<Frais> frais = fraisRepository.findByAnneeOrderByTypeAscLibelleAsc(a);
        Map<Long, List<AjustementFrais>> ajust = ajustementRepository.findByFraisAnnee(a).stream()
                .collect(Collectors.groupingBy(x -> x.getEleve().getId()));
        Map<Long, List<Paiement>> paie = paiementRepository.findByAnnee(a).stream()
                .collect(Collectors.groupingBy(p -> p.getEleve().getId()));
        return eleves.stream()
                .map(e -> calculer(e, frais, ajust.getOrDefault(e.getId(), List.of()), paie.getOrDefault(e.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Situation> situationsInscrits(Long classeId) {
        List<Eleve> eleves = classeId != null
                ? eleveRepository.findByClasse(classeRepository.findById(classeId).orElseThrow(() -> new IllegalArgumentException("Classe introuvable.")))
                : eleveRepository.findAll().stream().filter(e -> e.getClasse() != null).toList();
        return situations(eleves.stream()
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .toList());
    }

    /** Échéances dues par l'élève et imputation de ses paiements (d'abord le frais visé, puis les échéances les plus anciennes). */
    static Situation calculer(Eleve e, List<Frais> frais, List<AjustementFrais> ajustements, List<Paiement> paiements) {
        Map<Long, AjustementFrais> parFrais = ajustements.stream().collect(Collectors.toMap(a -> a.getFrais().getId(), a -> a, (x, y) -> x));
        Long classeId = e.getClasse() != null ? e.getClasse().getId() : null;
        List<Echeance> brutes = new ArrayList<>();
        for (Frais f : frais) {
            AjustementFrais aj = parFrais.get(f.getId());
            boolean classeOk = f.getClasse() == null || f.getClasse().getId().equals(classeId);
            boolean concerne = f.isObligatoire() ? classeOk && classeId != null : aj != null && aj.isSouscrit();
            if (!concerne) {
                continue;
            }
            long remise = aj != null ? Math.min(Math.max(0, aj.getRemise()), f.getMontant()) : 0;
            List<EcheanceFrais> tranches = f.getEcheances();
            long[] dus = tranches.stream().mapToLong(EcheanceFrais::getMontant).toArray();
            for (int i = dus.length - 1; i >= 0 && remise > 0; i--) { // la remise allège les dernières tranches
                long r = Math.min(dus[i], remise);
                dus[i] -= r;
                remise -= r;
            }
            for (int i = 0; i < tranches.size(); i++) {
                if (dus[i] > 0) {
                    brutes.add(new Echeance(f.getId(), f.getLibelle(), f.getType(), tranches.get(i).getLibelle(), tranches.get(i).getDateLimite(), dus[i], 0));
                }
            }
        }
        brutes.sort(Comparator.comparing(Echeance::dateLimite).thenComparing(x -> x.type().ordinal()));
        long[] paye = new long[brutes.size()];
        long pool = 0;
        for (Paiement p : paiements) {
            if (p.isAnnule()) {
                continue;
            }
            long reste = p.getMontant();
            if (p.getFrais() != null) {
                for (int i = 0; i < brutes.size() && reste > 0; i++) {
                    if (brutes.get(i).fraisId().equals(p.getFrais().getId())) {
                        long pris = Math.min(reste, brutes.get(i).du() - paye[i]);
                        paye[i] += pris;
                        reste -= pris;
                    }
                }
            }
            pool += reste;
        }
        for (int i = 0; i < brutes.size() && pool > 0; i++) {
            long pris = Math.min(pool, brutes.get(i).du() - paye[i]);
            paye[i] += pris;
            pool -= pris;
        }
        List<Echeance> echeances = new ArrayList<>();
        for (int i = 0; i < brutes.size(); i++) {
            Echeance b = brutes.get(i);
            echeances.add(new Echeance(b.fraisId(), b.frais(), b.type(), b.tranche(), b.dateLimite(), b.du(), paye[i]));
        }
        long du = echeances.stream().mapToLong(Echeance::du).sum();
        long regle = echeances.stream().mapToLong(Echeance::paye).sum();
        return new Situation(e.getId(), e.getPrenom(), e.getNom(), e.getPhotoPath(), classeId, e.getClasse() != null ? e.getClasse().getNom() : null,
                echeances, du, regle, du - regle, echeances.stream().filter(Echeance::enRetard).mapToLong(Echeance::reste).sum(), pool);
    }

    @Transactional(readOnly = true)
    public TableauDeBord tableauDeBord() {
        AnneeScolaire a = annee();
        List<Situation> sits = situationsInscrits(null);
        Map<Long, List<Situation>> parClasse = sits.stream().collect(Collectors.groupingBy(Situation::classeId));
        List<LigneClasse> classes = parClasse.values().stream()
                .map(l -> new LigneClasse(l.get(0).classeId(), l.get(0).classe(), l.size(),
                        l.stream().mapToLong(Situation::du).sum(), l.stream().mapToLong(Situation::paye).sum(),
                        l.stream().mapToLong(Situation::reste).sum(), l.stream().mapToLong(Situation::enRetard).sum(),
                        (int) l.stream().filter(s -> s.enRetard() > 0).count()))
                .sorted(Comparator.comparing(LigneClasse::classe, String.CASE_INSENSITIVE_ORDER)).toList();
        List<Paiement> valides = paiementRepository.findByAnnee(a).stream().filter(p -> !p.isAnnule()).toList();
        LocalDate auj = LocalDate.now();
        Map<ModePaiement, Long> parMode = new EnumMap<>(ModePaiement.class);
        valides.forEach(p -> parMode.merge(p.getMode(), p.getMontant(), Long::sum));
        return new TableauDeBord(
                sits.stream().mapToLong(Situation::du).sum(),
                valides.stream().mapToLong(Paiement::getMontant).sum(),
                sits.stream().mapToLong(Situation::reste).sum(),
                sits.stream().mapToLong(Situation::enRetard).sum(),
                (int) sits.stream().filter(s -> s.enRetard() > 0).count(), sits.size(),
                valides.stream().filter(p -> p.getDatePaiement().toLocalDate().equals(auj)).mapToLong(Paiement::getMontant).sum(),
                valides.stream().filter(p -> !p.getDatePaiement().toLocalDate().isBefore(auj.minusDays(30))).mapToLong(Paiement::getMontant).sum(),
                parMode, classes);
    }

    // ── Remises, abonnements, paiements ──────────────────────────────────────────────────────

    @Transactional
    public void ajuster(Long eleveId, Long fraisId, long remise, String motif, boolean souscrit) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new IllegalArgumentException("Élève introuvable."));
        Frais f = fraisParId(fraisId);
        if (remise < 0 || remise > f.getMontant()) {
            throw new IllegalArgumentException("La remise doit être comprise entre 0 et " + Montants.nombre(f.getMontant()) + ".");
        }
        if (f.isObligatoire()) {
            souscrit = false; // un frais obligatoire concerne déjà l'élève
        }
        var existant = ajustementRepository.findByEleveAndFrais(e, f);
        if (remise == 0 && !souscrit) {
            existant.ifPresent(ajustementRepository::delete);
            return;
        }
        AjustementFrais a = existant.orElseGet(() -> AjustementFrais.builder().eleve(e).frais(f).build());
        a.setRemise(remise);
        a.setMotif(motif != null && !motif.isBlank() ? motif.trim() : null);
        a.setSouscrit(souscrit);
        ajustementRepository.save(a);
    }

    @Transactional(readOnly = true)
    public Map<Long, AjustementFrais> ajustements(Long eleveId) {
        return ajustementRepository.findByFraisAnnee(annee()).stream().filter(a -> a.getEleve().getId().equals(eleveId))
                .collect(Collectors.toMap(a -> a.getFrais().getId(), a -> a));
    }

    @Transactional
    public Paiement encaisser(Long eleveId, long montant, ModePaiement mode, String reference, Long fraisId, String payeur, String par) {
        if (montant <= 0) {
            throw new IllegalArgumentException("Le montant doit être positif.");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Choisissez le mode de paiement.");
        }
        if (mode != ModePaiement.ESPECES && (reference == null || reference.isBlank())) {
            throw new IllegalArgumentException("Indiquez la référence de la transaction (" + mode.getLibelle() + ").");
        }
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new IllegalArgumentException("Élève introuvable."));
        AnneeScolaire a = annee();
        Frais f = null;
        if (fraisId != null) {
            f = fraisParId(fraisId);
            if (!f.getAnnee().getId().equals(a.getId())) {
                throw new IllegalArgumentException("Ce frais n'appartient pas à l'année en cours.");
            }
        }
        Paiement p = paiementRepository.save(Paiement.builder().eleve(e).annee(a).frais(f).montant(montant).mode(mode)
                .reference(reference != null && !reference.isBlank() ? reference.trim() : null)
                .payeur(payeur != null && !payeur.isBlank() ? payeur.trim() : null)
                .encaissePar(par).datePaiement(LocalDateTime.now()).build());
        p.setNumero("R" + a.getDateDebut().getYear() + "-" + String.format("%06d", p.getId()));
        Paiement enregistre = paiementRepository.save(p);
        prevenirPaiement(enregistre);
        return enregistre;
    }

    private void prevenirPaiement(Paiement p) {
        try {
            Eleve e = p.getEleve();
            if (e.getParent() != null) {
                notifications.notifier(e.getParent(), TypeNotification.PAIEMENT, "Paiement reçu : " + montants.f(p.getMontant()),
                        "Reçu " + p.getNumero() + " pour " + e.getPrenom() + " " + e.getNom() + " (" + p.getMode().getLibelle() + "). Merci.",
                        "/parent/scolarite", true);
            }
        } catch (RuntimeException ex) {
            log.warn("Notification de paiement non envoyée : {}", ex.getMessage());
        }
    }

    @Transactional
    public void annuler(Long paiementId, String motif, String par) {
        Paiement p = paiementParId(paiementId);
        if (p.isAnnule()) {
            throw new IllegalStateException("Ce paiement est déjà annulé.");
        }
        if (motif == null || motif.isBlank()) {
            throw new IllegalArgumentException("Indiquez le motif de l'annulation.");
        }
        p.setAnnule(true);
        p.setMotifAnnulation(motif.trim() + (par != null ? " (" + par + ")" : ""));
        p.setAnnuleLe(LocalDateTime.now());
        paiementRepository.save(p);
    }

    @Transactional(readOnly = true)
    public Paiement paiementParId(Long id) {
        return paiementRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Paiement introuvable."));
    }

    @Transactional(readOnly = true)
    public List<Paiement> paiements(Long eleveId) {
        return paiementRepository.findByEleveIdAndAnneeOrderByDatePaiementDesc(eleveId, annee());
    }

    @Transactional(readOnly = true)
    public List<Paiement> journal(LocalDate du, LocalDate au) {
        return paiementRepository.findByDatePaiementBetweenOrderByDatePaiementDesc(du.atStartOfDay(), au.plusDays(1).atStartOfDay().minusNanos(1));
    }

    /** Paiement en ligne confirmé par la direction : devient un encaissement (une seule fois par alerte). */
    @Transactional
    public Optional<Paiement> enregistrerPaiementEnLigne(Alert alerte) {
        if (alerte == null || alerte.getType() != AlertType.TUITION_PAYMENT || alerte.getStudentId() == null
                || alerte.getAmount() == null || alerte.getAmount() <= 0 || paiementRepository.existsByAlerteId(alerte.getId())) {
            return Optional.empty();
        }
        Eleve e = eleveRepository.findById(alerte.getStudentId()).orElse(null);
        if (e == null) {
            return Optional.empty();
        }
        AnneeScolaire a = annee();
        Frais inscription = fraisRepository.findByAnneeOrderByTypeAscLibelleAsc(a).stream()
                .filter(f -> f.getType() == TypeFrais.INSCRIPTION).findFirst().orElse(null);
        Paiement p = paiementRepository.save(Paiement.builder().eleve(e).annee(a).frais(inscription)
                .montant(Math.round(alerte.getAmount())).mode(ModePaiement.BANQUE_EN_LIGNE)
                .reference(alerte.getTransactionId()).payeur("Paiement en ligne").encaissePar("Banque partenaire")
                .datePaiement(alerte.getCreatedAt() != null ? alerte.getCreatedAt().toLocalDateTime() : LocalDateTime.now())
                .alerteId(alerte.getId()).build());
        p.setNumero("R" + a.getDateDebut().getYear() + "-" + String.format("%06d", p.getId()));
        Paiement enregistre = paiementRepository.save(p);
        prevenirPaiement(enregistre);
        return Optional.of(enregistre);
    }
}
