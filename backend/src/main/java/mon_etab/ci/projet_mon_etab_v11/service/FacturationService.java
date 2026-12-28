package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;
import mon_etab.ci.projet_mon_etab_v11.enums.Periodicite;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Abonnements des établissements à la plateforme : formules à prix fixe, factures par période (mensuelle,
 * trimestrielle ou annuelle selon l'établissement), paiements enregistrés à la main avec reçu.
 * <p>
 * Les factures d'une période sont émises {@value #AVANCE_JOURS} jours avant son début, à l'ouverture du
 * back-office ({@link #generer()}) : pas de tâche planifiée à surveiller. Un retard est signalé, la suspension
 * reste une décision de la plateforme. Tout se fait au nom de la plateforme.
 */
@Service
@RequiredArgsConstructor
public class FacturationService {

    /** Une période est facturée à partir de ce nombre de jours avant son début. */
    static final int AVANCE_JOURS = 7;
    /** Garde-fou : factures émises au plus par abonnement et par appel (date de début très ancienne). */
    private static final int MAX_PAR_APPEL = 36;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ExecutionEtablissement execution;
    private final FormuleRepository formules;
    private final AbonnementRepository abonnements;
    private final FactureRepository factures;
    private final PaiementPlateformeRepository paiements;
    private final EtablissementRepository etablissements;
    private final JournalService journal;

    /** Délai de paiement d'une facture, à compter du début de la période. */
    @Value("${app.facturation.delai-jours:15}")
    private int delaiJours;

    public enum Statut {
        A_PAYER("À payer"), EN_RETARD("En retard"), PAYEE("Payée"), ANNULEE("Annulée");

        private final String libelle;

        Statut(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() {
            return libelle;
        }
    }

    public record FormuleVue(Long id, String nom, String description, long prixMensuel, boolean active, long abonnes) {}

    public record SaisieFormule(String nom, String description, Long prixMensuel, Boolean active) {}

    public record AbonnementVue(Long formuleId, String formule, long prixMensuel, String periodicite, String periodiciteLibelle,
                                long montantPeriode, LocalDate dateDebut, LocalDate prochaineFacture, boolean actif) {}

    public record SaisieAbonnement(Long formuleId, Periodicite periodicite, LocalDate dateDebut) {}

    public record PaiementVue(Long id, String recu, long montant, LocalDate date, String mode, String modeLibelle,
                              String reference, String note, String enregistrePar) {}

    public record FactureVue(Long id, String numero, Long etablissementId, String etablissement, String libelle,
                             LocalDate periodeDebut, LocalDate periodeFin, long montant, long paye, long reste,
                             LocalDate emiseLe, LocalDate echeance, long joursRetard, String statut, String statutLibelle,
                             String motifAnnulation, List<PaiementVue> paiements) {}

    public record SaisiePaiement(Long montant, LocalDate date, ModePaiement mode, String reference, String note) {}

    /** Situation de facturation d'un établissement, pour le tableau de bord et la liste. */
    public record Situation(String formule, String periodicite, long du, long enRetard, long joursRetard) {}

    public record Choix(String valeur, String libelle) {}

    // ── Formules ──────────────────────────────────────────────────────────────────────────────

    public List<FormuleVue> formules() {
        return execution.enPlateforme(() -> {
            Map<Long, Long> abonnes = new HashMap<>();
            abonnements.findByActifTrue().forEach(a -> abonnes.merge(a.getFormule().getId(), 1L, Long::sum));
            return formules.findAll().stream().sorted(Comparator.comparing(Formule::getPrixMensuel).thenComparing(Formule::getId))
                    .map(f -> new FormuleVue(f.getId(), f.getNom(), f.getDescription(), f.getPrixMensuel(), f.isActive(),
                            abonnes.getOrDefault(f.getId(), 0L))).toList();
        });
    }

    public FormuleVue enregistrerFormule(Long id, SaisieFormule s) {
        if (!StringUtils.hasText(s.nom())) {
            throw new IllegalArgumentException("Le nom de la formule est obligatoire.");
        }
        if (s.prixMensuel() == null || s.prixMensuel() < 0) {
            throw new IllegalArgumentException("Le prix mensuel doit être un montant positif ou nul.");
        }
        Long enregistree = execution.enPlateforme(() -> {
            Formule f = id == null ? new Formule() : formules.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Formule introuvable."));
            f.setNom(s.nom().trim());
            f.setDescription(StringUtils.hasText(s.description()) ? s.description().trim() : null);
            f.setPrixMensuel(s.prixMensuel());
            f.setActive(s.active() == null || s.active());
            f = formules.save(f);
            journal.noter(DomaineJournal.PLATEFORME, id == null ? "Formule créée" : "Formule modifiée",
                    f.getNom() + " · " + f.getPrixMensuel() + " FCFA par mois");
            return f.getId();
        });
        return formules().stream().filter(f -> f.id().equals(enregistree)).findFirst().orElseThrow();
    }

    public List<Choix> periodicites() {
        return Arrays.stream(Periodicite.values()).map(p -> new Choix(p.name(), p.getLibelle())).toList();
    }

    // ── Abonnements ───────────────────────────────────────────────────────────────────────────

    public AbonnementVue abonnement(Long etablissement) {
        return execution.enPlateforme(() -> abonnements.findByEtablissementId(etablissement).map(FacturationService::vue).orElse(null));
    }

    /** Crée ou change l'abonnement ; un changement vaut à partir de la prochaine facture. */
    public AbonnementVue definirAbonnement(Long etablissement, SaisieAbonnement s) {
        if (s.formuleId() == null || s.periodicite() == null) {
            throw new IllegalArgumentException("Choisissez une formule et une périodicité.");
        }
        execution.enPlateforme(() -> {
            Etablissement e = etablissements.findById(etablissement)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Établissement introuvable."));
            Formule f = formules.findById(s.formuleId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Formule introuvable."));
            Abonnement a = abonnements.findByEtablissementId(etablissement).orElse(null);
            if (a == null || !a.isActif()) {
                if (!f.isActive()) {
                    throw new IllegalArgumentException("La formule « " + f.getNom() + " » n'est plus proposée.");
                }
                LocalDate debut = s.dateDebut() != null ? s.dateDebut() : LocalDate.now();
                if (a == null) {
                    a = Abonnement.builder().etablissement(e).build();
                }
                a.setDateDebut(debut);
                a.setProchaineFacture(debut);
                a.setActif(true);
            }
            a.setFormule(f);
            a.setPeriodicite(s.periodicite());
            abonnements.save(a);
            journal.noter(DomaineJournal.PLATEFORME, "Abonnement enregistré",
                    e.getNom() + " · " + f.getNom() + " · " + s.periodicite().getLibelle().toLowerCase(Locale.ROOT));
            return null;
        });
        generer();
        return abonnement(etablissement);
    }

    /** Résiliation : plus de nouvelle facture ; les factures déjà émises restent dues. */
    public AbonnementVue resilier(Long etablissement) {
        execution.enPlateforme(() -> {
            Abonnement a = abonnements.findByEtablissementId(etablissement)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucun abonnement."));
            a.setActif(false);
            abonnements.save(a);
            journal.noter(DomaineJournal.PLATEFORME, "Abonnement résilié", a.getEtablissement().getNom());
            return null;
        });
        return abonnement(etablissement);
    }

    // ── Factures ──────────────────────────────────────────────────────────────────────────────

    /** Émet les factures des périodes qui commencent d'ici {@value #AVANCE_JOURS} jours. Renvoie le nombre émis. */
    public int generer() {
        return generer(LocalDate.now());
    }

    int generer(LocalDate aujourdhui) {
        return execution.enPlateforme(() -> {
            int n = 0;
            LocalDate horizon = aujourdhui.plusDays(AVANCE_JOURS);
            for (Abonnement a : abonnements.findByActifTrue()) {
                for (int i = 0; i < MAX_PAR_APPEL && !a.getProchaineFacture().isAfter(horizon); i++) {
                    LocalDate debut = a.getProchaineFacture();
                    LocalDate suivant = debut.plusMonths(a.getPeriodicite().getMois());
                    LocalDate fin = suivant.minusDays(1);
                    long montant = a.getFormule().getPrixMensuel() * a.getPeriodicite().getMois();
                    Facture f = factures.save(Facture.builder().etablissement(a.getEtablissement())
                            .libelle("Abonnement " + a.getFormule().getNom() + " (" + a.getPeriodicite().getLibelle().toLowerCase(Locale.ROOT)
                                    + ") du " + JOUR.format(debut) + " au " + JOUR.format(fin))
                            .periodeDebut(debut).periodeFin(fin).montant(montant)
                            .emiseLe(aujourdhui).echeance(debut.plusDays(delaiJours)).build());
                    f.setNumero("F" + debut.getYear() + "-" + String.format("%06d", f.getId()));
                    factures.save(f);
                    a.setProchaineFacture(suivant);
                    n++;
                }
                abonnements.save(a);
            }
            if (n > 0) {
                journal.noter(DomaineJournal.PLATEFORME, "Factures émises", n + " facture(s)");
            }
            return n;
        });
    }

    public List<FactureVue> factures(Long etablissement) {
        return execution.enPlateforme(() -> (etablissement == null ? factures.findAllByOrderByEcheanceDescIdDesc()
                : factures.findByEtablissementIdOrderByEcheanceDescIdDesc(etablissement)).stream().map(this::vue).toList());
    }

    public FactureVue facture(Long id) {
        return execution.enPlateforme(() -> vue(trouver(id)));
    }

    public FactureVue payer(Long id, SaisiePaiement s) {
        if (s.montant() == null || s.montant() <= 0) {
            throw new IllegalArgumentException("Le montant doit être positif.");
        }
        if (s.mode() == null) {
            throw new IllegalArgumentException("Indiquez le mode de paiement.");
        }
        LocalDate date = s.date() != null ? s.date() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La date du paiement ne peut pas être dans le futur.");
        }
        return execution.enPlateforme(() -> {
            Facture f = trouver(id);
            if (f.isAnnulee()) {
                throw new IllegalArgumentException("Cette facture est annulée.");
            }
            long reste = f.getMontant() - f.paye();
            if (s.montant() > reste) {
                throw new IllegalArgumentException("Le montant dépasse le reste à payer (" + reste + " FCFA).");
            }
            var auth = SecurityContextHolder.getContext().getAuthentication();
            PaiementPlateforme p = paiements.save(PaiementPlateforme.builder().facture(f).montant(s.montant()).date(date).mode(s.mode())
                    .reference(texte(s.reference())).note(texte(s.note())).enregistrePar(auth == null ? null : auth.getName())
                    .enregistreLe(LocalDateTime.now()).build());
            p.setRecu("RP" + date.getYear() + "-" + String.format("%06d", p.getId()));
            paiements.save(p);
            f.getPaiements().add(p);
            journal.noter(DomaineJournal.PLATEFORME, "Paiement enregistré",
                    f.getEtablissement().getNom() + " · " + f.getNumero() + " · " + s.montant() + " FCFA · " + s.mode().getLibelle() + " · reçu " + p.getRecu());
            return vue(f);
        });
    }

    public FactureVue annuler(Long id, String motif) {
        if (!StringUtils.hasText(motif)) {
            throw new IllegalArgumentException("Le motif d'annulation est obligatoire.");
        }
        return execution.enPlateforme(() -> {
            Facture f = trouver(id);
            if (!f.getPaiements().isEmpty()) {
                throw new IllegalArgumentException("Une facture déjà réglée, même en partie, ne s'annule pas.");
            }
            f.setAnnulee(true);
            f.setMotifAnnulation(motif.trim());
            f.setAnnuleeLe(LocalDateTime.now());
            factures.save(f);
            journal.noter(DomaineJournal.PLATEFORME, "Facture annulée", f.getEtablissement().getNom() + " · " + f.getNumero() + " · " + motif.trim());
            return vue(f);
        });
    }

    /** Par établissement : formule, sommes dues et en retard (à appeler au nom de la plateforme). */
    Map<Long, Situation> situations() {
        LocalDate aujourdhui = LocalDate.now();
        Map<Long, Abonnement> abos = new HashMap<>();
        abonnements.findAll().forEach(a -> abos.put(a.getEtablissement().getId(), a));
        Map<Long, long[]> sommes = new HashMap<>(); // dû, en retard, jours de retard max
        for (Facture f : factures.findAll()) {
            if (f.isAnnulee()) continue;
            long reste = f.getMontant() - f.paye();
            if (reste <= 0) continue;
            long[] s = sommes.computeIfAbsent(f.getEtablissement().getId(), k -> new long[3]);
            s[0] += reste;
            if (f.getEcheance().isBefore(aujourdhui)) {
                s[1] += reste;
                s[2] = Math.max(s[2], ChronoUnit.DAYS.between(f.getEcheance(), aujourdhui));
            }
        }
        Map<Long, Situation> m = new HashMap<>();
        Set<Long> ids = new HashSet<>(abos.keySet());
        ids.addAll(sommes.keySet());
        for (Long id : ids) {
            Abonnement a = abos.get(id);
            long[] s = sommes.getOrDefault(id, new long[3]);
            m.put(id, new Situation(a == null || !a.isActif() ? null : a.getFormule().getNom(),
                    a == null || !a.isActif() ? null : a.getPeriodicite().getLibelle(), s[0], s[1], s[2]));
        }
        return m;
    }

    // ── Outils ────────────────────────────────────────────────────────────────────────────────

    private Facture trouver(Long id) {
        return factures.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facture introuvable."));
    }

    private static AbonnementVue vue(Abonnement a) {
        return new AbonnementVue(a.getFormule().getId(), a.getFormule().getNom(), a.getFormule().getPrixMensuel(),
                a.getPeriodicite().name(), a.getPeriodicite().getLibelle(),
                a.getFormule().getPrixMensuel() * a.getPeriodicite().getMois(), a.getDateDebut(), a.getProchaineFacture(), a.isActif());
    }

    private FactureVue vue(Facture f) {
        long paye = f.paye();
        LocalDate aujourdhui = LocalDate.now();
        Statut s = f.isAnnulee() ? Statut.ANNULEE : paye >= f.getMontant() ? Statut.PAYEE
                : f.getEcheance().isBefore(aujourdhui) ? Statut.EN_RETARD : Statut.A_PAYER;
        long retard = s == Statut.EN_RETARD ? ChronoUnit.DAYS.between(f.getEcheance(), aujourdhui) : 0;
        return new FactureVue(f.getId(), f.getNumero(), f.getEtablissement().getId(), f.getEtablissement().getNom(), f.getLibelle(),
                f.getPeriodeDebut(), f.getPeriodeFin(), f.getMontant(), paye, f.isAnnulee() ? 0 : Math.max(0, f.getMontant() - paye),
                f.getEmiseLe(), f.getEcheance(), retard, s.name(), s.getLibelle(), f.getMotifAnnulation(),
                f.getPaiements().stream().map(p -> new PaiementVue(p.getId(), p.getRecu(), p.getMontant(), p.getDate(), p.getMode().name(),
                        p.getMode().getLibelle(), p.getReference(), p.getNote(), p.getEnregistrePar())).toList());
    }

    private static String texte(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }
}
