package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Espace Direction (Angular) : frais de l'année, encaissements, remises, relances, journal de caisse et paiements d'inscription en ligne. */
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class ScolariteWebController {

    private final ScolariteService scolarite;
    private final RelanceService relances;
    private final Montants montants;
    private final ClasseRepository classeRepository;
    private final EleveRepository eleveRepository;
    private final AlertRepository alertRepository;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}
    public record Code(String code, String libelle) {}
    public record ParMode(String mode, String libelle, long montant) {}
    public record LigneClasse(Long classeId, String classe, int eleves, long du, long paye, long reste, long enRetard, int elevesEnRetard, int taux) {}
    public record TableauDeBord(long du, long encaisse, long reste, long enRetard, int elevesEnRetard, int eleves, long encaisseAujourdhui,
                                long encaisse30j, int taux, List<ParMode> parMode, List<LigneClasse> classes) {}
    public record Echeance(Long fraisId, String frais, String tranche, LocalDate dateLimite, long du, long paye, long reste, boolean enRetard, String statut) {}
    public record Situation(Long eleveId, String prenom, String nom, String photo, Long classeId, String classe, long du, long paye, long reste,
                            long enRetard, long avance, LocalDate prochaine, long prochaineReste, List<Echeance> echeances) {}
    public record Accueil(String annee, String devise, int nbFrais, boolean emailDisponible, TableauDeBord tdb, List<Situation> situations, List<Ref> classes) {}

    public record Tranche(String libelle, Long montant, LocalDate dateLimite) {}
    public record Frais(Long id, String libelle, String type, String typeLibelle, Long classeId, String classe, boolean obligatoire, long montant, List<Tranche> tranches) {}
    public record ListeFrais(String annee, List<Frais> frais) {}
    public record ChoixFrais(String annee, LocalDate debutAnnee, List<Code> types, List<Ref> classes) {}
    public record SaisieFrais(String libelle, String type, Long classeId, Boolean obligatoire, List<Tranche> tranches) {}

    public record Paiement(Long id, String numero, LocalDateTime date, Long eleveId, String eleve, String classe, String objet, String mode,
                           String modeLibelle, String reference, String payeur, String encaissePar, long montant, boolean annule, String motifAnnulation) {}
    public record Service(Long fraisId, String libelle, long montant, boolean obligatoire, long remise, String motif, boolean souscrit) {}
    public record RelanceV(LocalDateTime date, String canal, long montant) {}
    public record EleveV(Long id, String prenom, String nom, String matricule, String photo, String classe, String parent) {}
    public record Fiche(EleveV eleve, String devise, Situation situation, List<Paiement> paiements, List<Service> services, List<Code> modes,
                        List<RelanceV> relances, String payeurDefaut) {}
    public record Encaissement(Long montant, String mode, String reference, Long fraisId, String payeur) {}
    public record Ajustement(Long remise, String motif, Boolean souscrit) {}
    public record Motif(String motif) {}
    public record DemandeRelance(List<Long> eleveIds, Long classeId) {}
    public record ResultatRelance(int emails, int sansEmail, String message) {}
    public record JournalCaisse(LocalDate du, LocalDate au, String devise, long total, List<ParMode> parMode, List<Paiement> paiements) {}

    public record AlerteV(Long id, String message, Long eleveId, String eleve, String classe, Double montant, String devise, String transaction,
                         java.time.OffsetDateTime creeLe, java.time.OffsetDateTime traiteLe) {}
    public record Inscriptions(List<AlerteV> aValider, List<AlerteV> confirmees, List<AlerteV> rejetees, List<EleveV> payes) {}

    // ── Tableau de bord et familles ─────────────────────────────────────────────────────────

    @GetMapping("/scolarite")
    public Accueil accueil(@RequestParam(required = false) Long classeId, @RequestParam(defaultValue = "tous") String filtre) {
        var t = scolarite.tableauDeBord();
        var tdb = new TableauDeBord(t.du(), t.encaisse(), t.reste(), t.enRetard(), t.elevesEnRetard(), t.eleves(), t.encaisseAujourdhui(),
                t.encaisse30j(), t.taux(), parMode(t.parMode()),
                t.classes().stream().map(c -> new LigneClasse(c.classeId(), c.classe(), c.eleves(), c.du(), c.paye(), c.reste(), c.enRetard(),
                        c.elevesEnRetard(), c.taux())).toList());
        var situations = scolarite.situationsInscrits(classeId).stream().filter(s -> switch (filtre) {
            case "retard" -> s.enRetard() > 0;
            case "solde" -> s.reste() == 0 && s.du() > 0;
            default -> true;
        }).map(ScolariteWebController::situation).toList();
        return new Accueil(scolarite.annee().getLibelle(), montants.devise(), scolarite.frais().size(), relances.emailDisponible(), tdb, situations, classes());
    }

    // ── Frais ───────────────────────────────────────────────────────────────────────────────

    @GetMapping("/scolarite/frais")
    public ListeFrais frais() {
        return new ListeFrais(scolarite.annee().getLibelle(), scolarite.frais().stream().map(ScolariteWebController::frais).toList());
    }

    @GetMapping("/scolarite/frais/choix")
    public ChoixFrais choixFrais() {
        var a = scolarite.annee();
        return new ChoixFrais(a.getLibelle(), a.getDateDebut(),
                Arrays.stream(TypeFrais.values()).map(t -> new Code(t.name(), t.getLibelle())).toList(), classes());
    }

    @GetMapping("/scolarite/frais/{id}")
    public Frais unFrais(@PathVariable Long id) {
        return frais(scolarite.fraisParId(id));
    }

    @PostMapping("/scolarite/frais")
    public Frais creerFrais(@RequestBody SaisieFrais s) {
        var f = enregistrer(null, s);
        journal.noter(DomaineJournal.FINANCES, "Enregistrement d'un frais", "Frais créé : " + resume(f));
        return f;
    }

    @PutMapping("/scolarite/frais/{id}")
    public Frais modifierFrais(@PathVariable Long id, @RequestBody SaisieFrais s) {
        scolarite.fraisParId(id);
        var f = enregistrer(id, s);
        journal.noter(DomaineJournal.FINANCES, "Enregistrement d'un frais", "Frais modifié : " + resume(f));
        return f;
    }

    @DeleteMapping("/scolarite/frais/{id}")
    public void supprimerFrais(@PathVariable Long id) {
        var f = frais(scolarite.fraisParId(id));
        scolarite.supprimerFrais(id);
        journal.noter(DomaineJournal.FINANCES, "Suppression d'un frais", "Frais supprimé : " + resume(f));
    }

    @PostMapping("/scolarite/frais/copier")
    public Map<String, Integer> copierFrais() {
        int n = scolarite.copierAnneePrecedente();
        journal.noter(DomaineJournal.FINANCES, "Reprise des frais de l'année précédente", n + " frais repris pour " + scolarite.annee().getLibelle());
        return Map.of("n", n);
    }

    private Frais enregistrer(Long id, SaisieFrais s) {
        TypeFrais type;
        try {
            type = TypeFrais.valueOf(Objects.toString(s.type(), ""));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Choisissez le type de frais.");
        }
        List<ScolariteService.Tranche> tranches = new ArrayList<>();
        for (Tranche t : s.tranches() == null ? List.<Tranche>of() : s.tranches()) {
            long m = t.montant() == null ? 0 : t.montant();
            if (m < 0) {
                throw new IllegalArgumentException("Le montant d'une tranche ne peut pas être négatif.");
            }
            if (m == 0 && t.dateLimite() == null) {
                continue;
            }
            tranches.add(new ScolariteService.Tranche(t.libelle(), m, t.dateLimite()));
        }
        return frais(scolarite.enregistrerFrais(id, s.libelle(), type, s.classeId(), Boolean.TRUE.equals(s.obligatoire()), tranches));
    }

    // ── Fiche élève ─────────────────────────────────────────────────────────────────────────

    @GetMapping("/scolarite/eleves/{id}")
    @Transactional(readOnly = true)
    public Fiche fiche(@PathVariable Long id) {
        Eleve e = eleve(id);
        var aj = scolarite.ajustements(id);
        var services = scolarite.frais().stream().map(f -> {
            var a = aj.get(f.getId());
            return new Service(f.getId(), f.getLibelle(), f.getMontant(), f.isObligatoire(), a != null ? a.getRemise() : 0,
                    a != null ? a.getMotif() : null, a != null && a.isSouscrit());
        }).toList();
        var parent = e.getParent();
        return new Fiche(eleveV(e), montants.devise(), situation(scolarite.situation(id)),
                scolarite.paiements(id).stream().map(ScolariteWebController::paiement).toList(), services,
                Arrays.stream(ModePaiement.values()).filter(m -> m != ModePaiement.BANQUE_EN_LIGNE).map(m -> new Code(m.name(), m.getLibelle())).toList(),
                relances.historique(id).stream().map(r -> new RelanceV(r.getDate(), r.getCanal(), r.getMontantEnRetard())).toList(),
                parent != null ? (Objects.toString(parent.getPrenom(), "") + " " + Objects.toString(parent.getNom(), "")).trim() : "");
    }

    @PostMapping("/scolarite/eleves/{id}/encaisser")
    public Paiement encaisser(@PathVariable Long id, @RequestBody Encaissement s, Principal principal) {
        Eleve e = eleve(id);
        ModePaiement mode;
        try {
            mode = ModePaiement.valueOf(Objects.toString(s.mode(), ""));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Choisissez le mode de paiement.");
        }
        if (mode == ModePaiement.BANQUE_EN_LIGNE) {
            throw new IllegalArgumentException("Les paiements en ligne sont enregistrés depuis la page Inscriptions.");
        }
        var p = scolarite.encaisser(id, s.montant() == null ? 0 : s.montant(), mode, s.reference(), s.fraisId(), s.payeur(), principal.getName());
        journal.noter(DomaineJournal.FINANCES, "Encaissement", "Reçu " + p.getNumero() + " : " + montants.f(p.getMontant()) + " ("
                + mode.getLibelle() + ") pour " + e.getPrenom() + " " + e.getNom());
        return paiement(p);
    }

    @PutMapping("/scolarite/eleves/{id}/ajustements/{fraisId}")
    public Situation ajuster(@PathVariable Long id, @PathVariable Long fraisId, @RequestBody Ajustement s) {
        Eleve e = eleve(id);
        var f = scolarite.fraisParId(fraisId);
        long remise = s.remise() == null ? 0 : s.remise();
        scolarite.ajuster(id, fraisId, remise, s.motif(), Boolean.TRUE.equals(s.souscrit()));
        journal.noter(DomaineJournal.FINANCES, "Remise ou souscription", e.getPrenom() + " " + e.getNom() + " · " + f.getLibelle()
                + (remise > 0 ? " · remise " + montants.f(remise) : "") + (!f.isObligatoire() ? (Boolean.TRUE.equals(s.souscrit()) ? " · abonné" : " · non abonné") : ""));
        return situation(scolarite.situation(id));
    }

    @PostMapping("/scolarite/paiements/{id}/annuler")
    public Paiement annuler(@PathVariable Long id, @RequestBody Motif s, Principal principal) {
        scolarite.annuler(id, s.motif(), principal.getName());
        var p = scolarite.paiementParId(id);
        journal.noter(DomaineJournal.FINANCES, "Annulation d'un paiement", "Reçu " + p.getNumero() + " (" + montants.f(p.getMontant()) + ") annulé : " + s.motif().trim());
        return paiement(p);
    }

    // ── Relances ────────────────────────────────────────────────────────────────────────────

    @PostMapping("/scolarite/relances")
    public ResultatRelance relancer(@RequestBody DemandeRelance s, Principal principal) {
        List<Long> ids = s.eleveIds() != null && !s.eleveIds().isEmpty() ? s.eleveIds()
                : scolarite.situationsInscrits(s.classeId()).stream().map(ScolariteService.Situation::eleveId).toList();
        var r = relances.relancer(ids, principal.getName());
        if (r.emails() == 0 && r.sansEmail() == 0) {
            return new ResultatRelance(0, 0, "Aucune famille en retard de paiement.");
        }
        journal.noter(DomaineJournal.FINANCES, "Envoi de relances", r.emails() + " e-mail(s), " + r.sansEmail() + " famille(s) sans e-mail");
        return new ResultatRelance(r.emails(), r.sansEmail(), r.emails() + " relance(s) envoyée(s) par e-mail."
                + (r.sansEmail() > 0 ? " " + r.sansEmail() + " famille(s) sans e-mail : imprimez les avis de relance." : ""));
    }

    // ── Journal de caisse ───────────────────────────────────────────────────────────────────

    @GetMapping("/scolarite/journal")
    public JournalCaisse journalCaisse(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        LocalDate fin = au != null ? au : LocalDate.now(), debut = du != null ? du : fin.withDayOfMonth(1);
        if (debut.isAfter(fin)) {
            throw new IllegalArgumentException("La date de début doit précéder la date de fin.");
        }
        var ps = scolarite.journal(debut, fin);
        Map<ModePaiement, Long> m = new EnumMap<>(ModePaiement.class);
        ps.stream().filter(p -> !p.isAnnule()).forEach(p -> m.merge(p.getMode(), p.getMontant(), Long::sum));
        return new JournalCaisse(debut, fin, montants.devise(), m.values().stream().mapToLong(Long::longValue).sum(), parMode(m),
                ps.stream().map(ScolariteWebController::paiement).toList());
    }

    // ── Paiements d'inscription en ligne ────────────────────────────────────────────────────

    @GetMapping("/inscriptions")
    public Inscriptions inscriptions() {
        var confirmees = alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.CONFIRMED);
        var payes = confirmees.stream().map(Alert::getStudentId).filter(Objects::nonNull).distinct()
                .map(i -> eleveRepository.findById(i).orElse(null)).filter(Objects::nonNull).map(ScolariteWebController::eleveV)
                .sorted(Comparator.comparing(EleveV::nom, String.CASE_INSENSITIVE_ORDER)).toList();
        return new Inscriptions(alertes(AlertStatus.PENDING), alertes(AlertStatus.CONFIRMED), alertes(AlertStatus.REJECTED), payes);
    }

    @PostMapping("/inscriptions/{id}/confirmer")
    public AlerteV confirmer(@PathVariable Long id) {
        Alert a = aValider(id);
        a.setStatus(AlertStatus.CONFIRMED);
        alertRepository.save(a);
        String recu = "";
        try {
            recu = scolarite.enregistrerPaiementEnLigne(a).map(p -> " · reçu " + p.getNumero()).orElse("");
        } catch (RuntimeException ignore) {
            // pas d'année ou d'élève : la confirmation reste valable
        }
        journal.noter(DomaineJournal.FINANCES, "Paiement d'inscription confirmé", "Alerte #" + id + " · " + description(a) + recu);
        return alerte(a);
    }

    @PostMapping("/inscriptions/{id}/rejeter")
    public AlerteV rejeter(@PathVariable Long id) {
        Alert a = aValider(id);
        a.setStatus(AlertStatus.REJECTED);
        alertRepository.save(a);
        journal.noter(DomaineJournal.FINANCES, "Paiement d'inscription rejeté", "Alerte #" + id + " · " + description(a));
        return alerte(a);
    }

    // ── Outils ──────────────────────────────────────────────────────────────────────────────

    private Alert aValider(Long id) {
        Alert a = alertRepository.findById(id).filter(x -> x.getType() == AlertType.TUITION_PAYMENT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement introuvable."));
        if (a.getStatus() != AlertStatus.PENDING) {
            throw new IllegalStateException("Ce paiement a déjà été " + (a.getStatus() == AlertStatus.CONFIRMED ? "confirmé." : "rejeté."));
        }
        return a;
    }

    private List<AlerteV> alertes(AlertStatus statut) {
        return alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, statut).stream()
                .sorted(Comparator.comparing(Alert::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::alerte).toList();
    }

    private AlerteV alerte(Alert a) {
        Eleve e = a.getStudentId() != null ? eleveRepository.findById(a.getStudentId()).orElse(null) : null;
        return new AlerteV(a.getId(), a.getMessage(), a.getStudentId(), e != null ? e.getPrenom() + " " + e.getNom() : null,
                e != null && e.getClasse() != null ? e.getClasse().getNom() : null, a.getAmount(),
                a.getCurrency() == null || a.getCurrency().isBlank() || a.getCurrency().equalsIgnoreCase("XOF") ? "FCFA" : a.getCurrency(),
                a.getTransactionId(), a.getCreatedAt(), a.getUpdatedAt());
    }

    private String description(Alert a) {
        var v = alerte(a);
        return (v.eleve() != null ? v.eleve() + " · " : "") + (a.getAmount() != null ? montants.f(Math.round(a.getAmount())) : "montant inconnu")
                + (a.getTransactionId() != null ? " · transaction " + a.getTransactionId() : "");
    }

    private Eleve eleve(Long id) {
        return eleveRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Élève introuvable."));
    }

    private List<Ref> classes() {
        return classeRepository.findAll().stream().map(c -> new Ref(c.getId(), c.getNom()))
                .sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static List<ParMode> parMode(Map<ModePaiement, Long> m) {
        return m.entrySet().stream().map(e -> new ParMode(e.getKey().name(), e.getKey().getLibelle(), e.getValue())).toList();
    }

    private static EleveV eleveV(Eleve e) {
        var p = e.getParent();
        return new EleveV(e.getId(), e.getPrenom(), e.getNom(), e.getMatricule(), PhotoService.url(e.getPhotoPath()),
                e.getClasse() != null ? e.getClasse().getNom() : null, p != null ? (Objects.toString(p.getPrenom(), "") + " " + Objects.toString(p.getNom(), "")).trim() : null);
    }

    private static Situation situation(ScolariteService.Situation s) {
        var prochaine = s.prochaine();
        return new Situation(s.eleveId(), s.prenom(), s.nom(), PhotoService.url(s.photoPath()), s.classeId(), s.classe(), s.du(), s.paye(),
                s.reste(), s.enRetard(), s.avance(), prochaine != null ? prochaine.dateLimite() : null, prochaine != null ? prochaine.reste() : 0,
                s.echeances().stream().map(e -> new Echeance(e.fraisId(), e.frais(), e.tranche(), e.dateLimite(), e.du(), e.paye(), e.reste(),
                        e.enRetard(), e.statut())).toList());
    }

    private static Frais frais(mon_etab.ci.projet_mon_etab_v11.entity.Frais f) {
        return new Frais(f.getId(), f.getLibelle(), f.getType().name(), f.getType().getLibelle(), f.getClasse() != null ? f.getClasse().getId() : null,
                f.getClasse() != null ? f.getClasse().getNom() : null, f.isObligatoire(), f.getMontant(),
                f.getEcheances().stream().map(e -> new Tranche(e.getLibelle(), e.getMontant(), e.getDateLimite())).toList());
    }

    private String resume(Frais f) {
        return f.libelle() + " (" + f.typeLibelle() + ", " + (f.classe() != null ? f.classe() : "toutes les classes") + ", " + montants.f(f.montant())
                + ", " + f.tranches().size() + " tranche(s))";
    }

    private static Paiement paiement(mon_etab.ci.projet_mon_etab_v11.entity.Paiement p) {
        var e = p.getEleve();
        return new Paiement(p.getId(), p.getNumero(), p.getDatePaiement(), e.getId(), e.getPrenom() + " " + e.getNom(),
                e.getClasse() != null ? e.getClasse().getNom() : null, p.getFrais() != null ? p.getFrais().getLibelle() : null,
                p.getMode().name(), p.getMode().getLibelle(), p.getReference(), p.getPayeur(), p.getEncaissePar(), p.getMontant(), p.isAnnule(),
                p.getMotifAnnulation());
    }
}
