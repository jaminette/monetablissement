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
    private final DocumentPdfService pdf;
    private final EnvoiMail mail;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** Émetteur imprimé sur les factures : nom, puis coordonnées séparées par « | ». */
    @Value("${app.facturation.emetteur:Smart Academy}")
    private String emetteurNom;
    @Value("${app.facturation.coordonnees:}")
    private String emetteurCoordonnees;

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
                             String motifAnnulation, List<PaiementVue> paiements, LocalDateTime relanceeLe) {}

    /** Résultat d'une relance : factures relancées et e-mails partis. */
    public record Relance(int factures, int envois) {}

    /** Objet de l'avis envoyé à la direction d'un établissement. */
    enum Avis { NOUVELLE, RAPPEL, RETARD }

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
        List<Long> emises = new ArrayList<>();
        int total = execution.enPlateforme(() -> {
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
                    emises.add(f.getId());
                    n++;
                }
                abonnements.save(a);
            }
            if (n > 0) {
                journal.noter(DomaineJournal.PLATEFORME, "Factures émises", n + " facture(s)");
            }
            return n;
        });
        if (!emises.isEmpty() && mail.disponible()) {
            java.util.concurrent.CompletableFuture.runAsync(() -> emises.forEach(id -> prevenir(id, Avis.NOUVELLE)));
        }
        return total;
    }

    /** Chaque matin : factures des périodes qui commencent bientôt, puis relance des factures passées en retard la veille. */
    @org.springframework.scheduling.annotation.Scheduled(cron = "${app.facturation.cron:0 15 6 * * *}")
    public void tacheQuotidienne() {
        try {
            generer();
            if (mail.disponible()) {
                LocalDate hier = LocalDate.now().minusDays(1);
                List<Long> retards = execution.enPlateforme(() -> factures.findAll().stream()
                        .filter(f -> !f.isAnnulee() && f.getEcheance().equals(hier) && f.paye() < f.getMontant()).map(Facture::getId).toList());
                retards.forEach(id -> prevenir(id, Avis.RETARD));
            }
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(FacturationService.class).warn("Facturation quotidienne : {}", e.getMessage());
        }
    }

    /** Prévient la direction de l'établissement (et son adresse e-mail) d'une facture ; renvoie le nombre d'e-mails partis. */
    int prevenir(Long id, Avis avis) {
        try {
            FactureVue f = facture(id);
            List<String> a = new ArrayList<>(jdbc.queryForList(
                    "select email from utilisateur where etablissement_id = ? and role = 'ADMIN'", String.class, f.etablissementId()));
            jdbc.queryForList("select email from etablissements where id = ? and email is not null", String.class, f.etablissementId())
                    .forEach(e -> { if (!a.contains(e)) a.add(e); });
            String sujet = switch (avis) {
                case NOUVELLE -> "Nouvelle facture ";
                case RAPPEL -> "Rappel : facture ";
                case RETARD -> "Facture en retard ";
            } + f.numero() + " · " + emetteur().nom();
            String intro = switch (avis) {
                case NOUVELLE -> "Une nouvelle facture d'abonnement a été émise pour " + f.etablissement() + ".";
                case RAPPEL -> "Pour rappel, la facture " + f.numero() + " arrive à échéance le " + JOUR.format(f.echeance()) + ".";
                case RETARD -> "La facture " + f.numero() + " est arrivée à échéance le " + JOUR.format(f.echeance()) + " sans être soldée.";
            };
            String texte = "Bonjour,\n\n" + intro
                    + "\n\n" + f.libelle() + "\nMontant : " + f.montant() + " FCFA\nReste à payer : " + f.reste() + " FCFA"
                    + "\nÉchéance : " + JOUR.format(f.echeance())
                    + "\n\nLa facture se télécharge dans votre espace Direction, rubrique « Abonnement ».\n\n" + emetteur().nom();
            int n = 0;
            for (String dest : a) {
                if (mail.envoyer(dest, sujet, texte)) {
                    n++;
                }
            }
            return n;
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(FacturationService.class).warn("Facture {} : e-mail non envoyé ({})", id, e.getMessage());
            return 0;
        }
    }

    /** Relance à la main d'une facture ouverte (rappel avant l'échéance, avis de retard après). */
    public Relance relancer(Long id) {
        if (!mail.disponible()) {
            throw new IllegalArgumentException("Aucun serveur d'e-mail n'est configuré : la relance ne peut pas partir.");
        }
        FactureVue f = facture(id);
        if (f.reste() <= 0) {
            throw new IllegalArgumentException("La facture " + f.numero() + " n'a plus rien à payer.");
        }
        int n = prevenir(id, Statut.EN_RETARD.name().equals(f.statut()) ? Avis.RETARD : Avis.RAPPEL);
        if (n == 0) {
            throw new IllegalArgumentException("Aucun e-mail n'est parti : l'établissement n'a pas d'adresse ou l'envoi a échoué.");
        }
        noterRelance(List.of(id), f.numero() + " · " + f.etablissement() + " · " + n + " e-mail(s)");
        return new Relance(1, n);
    }

    /** Relance toutes les factures en retard. */
    public Relance relancerRetards() {
        if (!mail.disponible()) {
            throw new IllegalArgumentException("Aucun serveur d'e-mail n'est configuré : la relance ne peut pas partir.");
        }
        List<Long> retards = factures(null).stream().filter(f -> Statut.EN_RETARD.name().equals(f.statut())).map(FactureVue::id).toList();
        int envois = 0;
        List<Long> relancees = new ArrayList<>();
        for (Long id : retards) {
            int n = prevenir(id, Avis.RETARD);
            if (n > 0) {
                envois += n;
                relancees.add(id);
            }
        }
        if (!relancees.isEmpty()) {
            noterRelance(relancees, relancees.size() + " facture(s) en retard · " + envois + " e-mail(s)");
        }
        return new Relance(relancees.size(), envois);
    }

    private void noterRelance(List<Long> ids, String detail) {
        execution.enPlateforme(() -> {
            LocalDateTime maintenant = LocalDateTime.now();
            factures.findAllById(ids).forEach(x -> x.setRelanceeLe(maintenant));
            factures.flush();
            journal.noter(DomaineJournal.PLATEFORME, "Relance de facture", detail);
            return null;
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

    // ── Documents ─────────────────────────────────────────────────────────────────────────────

    /** Facture en PDF ; avec {@code etablissement}, seulement si elle lui appartient (espace Direction). */
    public byte[] pdfFacture(Long id, Long etablissement) {
        return execution.enPlateforme(() -> {
            Facture f = trouver(id, etablissement);
            return pdf.facturePlateforme(emetteur(), client(f.getEtablissement()), vue(f), null);
        });
    }

    /** Reçu d'un paiement en PDF. */
    public byte[] pdfRecu(Long id, Long paiement, Long etablissement) {
        return execution.enPlateforme(() -> {
            Facture f = trouver(id, etablissement);
            FactureVue v = vue(f);
            PaiementVue pv = v.paiements().stream().filter(x -> x.id().equals(paiement)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement introuvable."));
            return pdf.facturePlateforme(emetteur(), client(f.getEtablissement()), v, pv);
        });
    }

    public String numero(Long id, Long paiement) {
        return execution.enPlateforme(() -> {
            Facture f = trouver(id);
            if (paiement == null) return f.getNumero();
            return f.getPaiements().stream().filter(x -> x.getId().equals(paiement)).map(PaiementPlateforme::getRecu).findFirst().orElse("recu");
        });
    }

    private Facture trouver(Long id, Long etablissement) {
        Facture f = trouver(id);
        if (etablissement != null && !f.getEtablissement().getId().equals(etablissement)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Facture introuvable.");
        }
        return f;
    }

    private DocumentPdfService.Emetteur emetteur() {
        List<String> lignes = Arrays.stream((emetteurCoordonnees == null ? "" : emetteurCoordonnees).split("\\|"))
                .map(String::strip).filter(x -> !x.isEmpty()).toList();
        return new DocumentPdfService.Emetteur(StringUtils.hasText(emetteurNom) ? emetteurNom.strip() : "Smart Academy",
                lignes.isEmpty() ? List.of("Gestion scolaire en ligne") : lignes);
    }

    private static DocumentPdfService.Client client(Etablissement e) {
        return new DocumentPdfService.Client(e.getNom(), e.getVille(), e.getPays(), e.getEmail(), e.getTelephone());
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
                        p.getMode().getLibelle(), p.getReference(), p.getNote(), p.getEnregistrePar())).toList(), f.getRelanceeLe());
    }

    private static String texte(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }
}
