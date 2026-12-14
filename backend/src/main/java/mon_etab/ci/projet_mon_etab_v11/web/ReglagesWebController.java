package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.ParametresEtablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AppSettingService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;

/** Espace Direction (Angular) : paramètres de l'établissement, sauvegardes, banque. */
@Slf4j
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class ReglagesWebController {

    private final ParametresService parametres;
    private final BaremeService baremeService;
    private final CalendrierScolaire calendrier;
    private final SauvegardeService sauvegardes;
    private final BankIntegrationService banque;
    private final AppSettingService appSettings;
    private final JournalService journal;

    public record Code(String code, String libelle) {}

    // ── Paramètres ──────────────────────────────────────────────────────────────────────────

    public record Etablissement(String nom, String sigle, String codeEtablissement, String directionRegionale, String typeEtablissement,
                                String adresse, String ville, String pays, String telephone, String email, String siteWeb,
                                Double fraisInscription, String devise, String banqueEtablissementId, String banqueCompteId, String banqueNumeroCompte) {}
    public record PageParametres(Etablissement p, List<Code> types, String annee, int nombrePeriodes, String nomPeriode,
                                 String defautEtablissementId, String defautCompteId, String defautNumeroCompte) {}

    /** Champs comparés pour le journal (libellé lisible → valeur). */
    private static final Map<String, Function<Etablissement, Object>> CHAMPS = new LinkedHashMap<>();
    static {
        CHAMPS.put("nom", Etablissement::nom);
        CHAMPS.put("sigle", Etablissement::sigle);
        CHAMPS.put("code établissement", Etablissement::codeEtablissement);
        CHAMPS.put("DRENA", Etablissement::directionRegionale);
        CHAMPS.put("type", Etablissement::typeEtablissement);
        CHAMPS.put("adresse", Etablissement::adresse);
        CHAMPS.put("ville", Etablissement::ville);
        CHAMPS.put("pays", Etablissement::pays);
        CHAMPS.put("téléphone", Etablissement::telephone);
        CHAMPS.put("e-mail", Etablissement::email);
        CHAMPS.put("site web", Etablissement::siteWeb);
        CHAMPS.put("frais d'inscription", Etablissement::fraisInscription);
        CHAMPS.put("devise", Etablissement::devise);
        CHAMPS.put("identifiant bancaire de l'établissement", Etablissement::banqueEtablissementId);
        CHAMPS.put("identifiant du compte", Etablissement::banqueCompteId);
        CHAMPS.put("numéro du compte", Etablissement::banqueNumeroCompte);
    }

    @GetMapping("/parametres")
    public PageParametres parametres() {
        return new PageParametres(etablissement(parametres.get()),
                Arrays.stream(TypeEtablissement.values()).map(t -> new Code(t.name(), t.getLibelle())).toList(),
                calendrier.getLibelleAnnee(), calendrier.getNombrePeriodes(), calendrier.getNomPeriode(),
                parametres.etablissementId(), parametres.compteId(), parametres.numeroCompte());
    }

    @PutMapping("/parametres")
    public PageParametres enregistrerParametres(@RequestBody Etablissement s) {
        var actuel = parametres.get();
        Etablissement avant = etablissement(actuel);
        String email = t(s.email());
        if (email != null && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Adresse e-mail de l'établissement invalide.");
        }
        String devise = t(s.devise());
        if (devise != null && !devise.matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException("La devise s'écrit en trois lettres (XOF, EUR…).");
        }
        if (s.fraisInscription() != null && s.fraisInscription() < 0) {
            throw new IllegalArgumentException("Les frais d'inscription ne peuvent pas être négatifs.");
        }
        String site = t(s.siteWeb());
        if (site != null && !site.matches("(?i)https?://\\S+")) {
            throw new IllegalArgumentException("Le site web doit commencer par http:// ou https://.");
        }
        TypeEtablissement type;
        try {
            type = s.typeEtablissement() == null ? TypeEtablissement.SECONDAIRE : TypeEtablissement.valueOf(s.typeEtablissement());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Type d'établissement inconnu.");
        }
        actuel.setNom(t(s.nom()));
        actuel.setSigle(t(s.sigle()));
        actuel.setCodeEtablissement(t(s.codeEtablissement()));
        actuel.setDirectionRegionale(t(s.directionRegionale()));
        actuel.setTypeEtablissement(type);
        actuel.setAdresse(t(s.adresse()));
        actuel.setVille(t(s.ville()));
        actuel.setPays(t(s.pays()));
        actuel.setTelephone(t(s.telephone()));
        actuel.setEmail(email == null ? null : email.toLowerCase(Locale.ROOT));
        actuel.setSiteWeb(site);
        actuel.setFraisInscription(s.fraisInscription());
        actuel.setDevise(devise == null ? "XOF" : devise.toUpperCase(Locale.ROOT));
        actuel.setBanqueEtablissementId(t(s.banqueEtablissementId()));
        actuel.setBanqueCompteId(t(s.banqueCompteId()));
        actuel.setBanqueNumeroCompte(t(s.banqueNumeroCompte()));
        parametres.enregistrer(actuel);
        baremeService.oublier(); // le barème recommandé suit le type d'établissement
        Etablissement apres = etablissement(parametres.get());
        List<String> modifies = CHAMPS.entrySet().stream()
                .filter(e -> !Objects.equals(e.getValue().apply(avant), e.getValue().apply(apres))).map(Map.Entry::getKey).toList();
        if (!modifies.isEmpty()) {
            journal.noter(DomaineJournal.PARAMETRES, "Paramètres de l'établissement", "Modifié : " + String.join(", ", modifies));
        }
        return parametres();
    }

    private static Etablissement etablissement(ParametresEtablissement p) {
        return new Etablissement(p.getNom(), p.getSigle(), p.getCodeEtablissement(), p.getDirectionRegionale(),
                p.getTypeEtablissement() != null ? p.getTypeEtablissement().name() : TypeEtablissement.SECONDAIRE.name(),
                p.getAdresse(), p.getVille(), p.getPays(), p.getTelephone(), p.getEmail(), p.getSiteWeb(), p.getFraisInscription(), p.getDevise(),
                p.getBanqueEtablissementId(), p.getBanqueCompteId(), p.getBanqueNumeroCompte());
    }

    // ── Sauvegardes ─────────────────────────────────────────────────────────────────────────

    public record FichierV(String nom, long taille, String tailleLisible, LocalDateTime date) {}
    public record Sauvegardes(boolean disponible, String base, String dossier, boolean auto, int conserver, String restauration, List<FichierV> fichiers) {}

    @GetMapping("/sauvegardes")
    public Sauvegardes sauvegardes() {
        var liste = sauvegardes.liste();
        return new Sauvegardes(sauvegardes.getBase() != null, sauvegardes.getBase(), sauvegardes.getDossier().toString(), sauvegardes.isAuto(),
                sauvegardes.getConserver(), sauvegardes.commandeRestauration(liste.isEmpty() ? "monetab-AAAAMMJJ-HHMMSS.dump" : liste.get(0).nom()),
                liste.stream().map(f -> new FichierV(f.nom(), f.taille(), f.tailleLisible(), f.date())).toList());
    }

    /** Crée une sauvegarde (journalisée par le service). */
    @PostMapping("/sauvegardes")
    public Map<String, Object> sauvegarder() {
        if (sauvegardes.getBase() == null) {
            throw new IllegalStateException("La base utilisée n'est pas PostgreSQL : les sauvegardes ne sont pas disponibles dans cet environnement.");
        }
        var f = sauvegardes.sauvegarder();
        return Map.of("message", "Sauvegarde créée : " + f.nom() + " (" + f.tailleLisible() + ").", "page", sauvegardes());
    }

    // ── Banque ──────────────────────────────────────────────────────────────────────────────

    public record Banque(String id, String nom, String bic, String swift, String pays) {}
    public record TypeCompte(Integer id, String nom) {}
    public record PageBanque(String compteId, String etablissementId, String nomEtablissement, boolean banquesDisponibles, List<Banque> banques,
                             List<TypeCompte> typesComptes) {}
    public record Solde(Double solde, String devise, OffsetDateTime majLe) {}
    public record Transaction(String id, OffsetDateTime date, String libelle, String type, Double montant, String devise, String statut) {}
    public record OuvertureCompte(String etablissementId, String nomEtablissement, String directeur, String adresse, String email, String contact,
                                  Double depotInitial, Integer typeCompte, Integer banque) {}
    public record Association(String compteId) {}
    public record Virement(String type, String compteDebite, String compteCredite, Double montant, String libelle) {}
    public record Paie(String etablissementId, String mois) {}
    public record LignePaie(String enseignantId, String enseignant, String compte, Double salaire, Double prime, Double verse) {}
    public record ResultatPaie(String mois, String etablissement, Integer enseignantsPayes, Double total, Double nouveauSolde,
                               OffsetDateTime execution, List<LignePaie> paiements) {}
    public record Bourse(String etablissementId, String eleveId, String mois) {}
    public record Resultat(String message, Object donnees) {}

    private static final Set<String> TYPES_VIREMENT = Set.of("TRANSFER", "SALARY", "SCHOLARSHIP", "TUITION");

    @GetMapping("/banque")
    public PageBanque banque() {
        List<Banque> banques;
        boolean dispo = true;
        try {
            banques = Optional.ofNullable(banque.listBanks()).orElse(List.of()).stream()
                    .map(b -> new Banque(b.getId(), b.getName(), b.getBic(), b.getSwift(), b.getCountry())).toList();
        } catch (RuntimeException e) {
            log.warn("Liste des banques indisponible : {}", e.getMessage());
            banques = List.of();
            dispo = false;
        }
        List<TypeCompte> types;
        try {
            types = Optional.ofNullable(appSettings.getPublicAccountTypes()).orElse(List.of()).stream().map(x -> new TypeCompte(x.id(), x.name())).toList();
        } catch (RuntimeException e) {
            types = List.of();
        }
        return new PageBanque(t(parametres.compteId()), t(parametres.etablissementId()), parametres.nomEtablissement(), dispo, banques, types);
    }

    @GetMapping("/banque/solde")
    public Solde solde(@RequestParam String compte) {
        String c = requis(compte, "Indiquez le compte.");
        BalanceDTO b = resoudreSolde(c);
        if (b == null) {
            throw new IllegalStateException("Solde introuvable : vérifiez l'identifiant du compte ou réessayez (la banque ne répond peut-être pas).");
        }
        return new Solde(b.getBalance(), b.getCurrency(), b.getUpdatedAt());
    }

    @GetMapping("/banque/transactions")
    public List<Transaction> transactions(@RequestParam String compte, @RequestParam(required = false) LocalDate du,
                                          @RequestParam(required = false) LocalDate au, @RequestParam(required = false) String type,
                                          @RequestParam(defaultValue = "50") int limite) {
        String c = requis(compte, "Indiquez le compte.");
        LocalDate fin = au != null ? au : LocalDate.now();
        LocalDate debut = du != null ? du : fin.minusDays(30);
        if (debut.isAfter(fin)) {
            throw new IllegalArgumentException("La date de début doit précéder la date de fin.");
        }
        String numero = numeroDeCompte(c);
        if (numero == null) {
            throw new IllegalStateException("Compte introuvable auprès de la banque.");
        }
        List<TransactionDTO> txs = banque.getIntegrationTransactionsByAccountNumber(numero, debut.toString(), fin.toString(),
                StringUtils.hasText(type) ? type : null, Math.max(1, Math.min(limite, 200)));
        return Optional.ofNullable(txs).orElse(List.of()).stream().map(x -> new Transaction(x.getId(), x.getDate(), x.getDescription(), x.getType(),
                x.getAmount(), x.getCurrency(), x.getStatus())).toList();
    }

    @PostMapping("/banque/compte-etablissement")
    public Resultat ouvrirCompte(@RequestBody OuvertureCompte s) {
        if (!StringUtils.hasText(s.etablissementId()) || !StringUtils.hasText(s.nomEtablissement()) || !StringUtils.hasText(s.directeur())
                || !StringUtils.hasText(s.adresse()) || !StringUtils.hasText(s.email()) || !StringUtils.hasText(s.contact())
                || s.typeCompte() == null || s.banque() == null || s.depotInitial() == null) {
            throw new IllegalArgumentException("Tous les champs sont obligatoires.");
        }
        if (s.depotInitial() < 0) {
            throw new IllegalArgumentException("Le dépôt initial ne peut pas être négatif.");
        }
        var resp = banque.createEstablishmentAccount(CreateEstablishmentAccountRequest.builder()
                .establishment_id(s.etablissementId().trim()).establishment_name(s.nomEtablissement().trim()).director_name(s.directeur().trim())
                .address(s.adresse().trim()).email(s.email().trim()).contact(s.contact().trim()).initial_deposit(s.depotInitial())
                .account_type(s.typeCompte()).bank(s.banque()).build());
        boolean ok = resp != null && (Boolean.TRUE.equals(resp.getSuccess()) || (resp.getStatus() != null && resp.getStatus().toUpperCase().contains("OK"))
                || StringUtils.hasText(resp.getAccountId()));
        if (!ok) {
            throw new IllegalStateException("La banque a refusé l'ouverture du compte : " + (resp != null && resp.getMessage() != null ? resp.getMessage() : "réponse vide."));
        }
        if (StringUtils.hasText(resp.getAccountId())) {
            enregistrerCompte(resp.getAccountId().trim(), resp.getAccountNumber());
        }
        journal.noter(DomaineJournal.FINANCES, "Ouverture du compte de l'établissement", s.etablissementId().trim()
                + (resp.getAccountId() != null ? " · compte " + resp.getAccountId() : ""));
        return new Resultat("Compte de l'établissement ouvert" + (resp.getAccountId() != null ? " (" + resp.getAccountId() + ")" : "") + ".", banque());
    }

    @PostMapping("/banque/associer")
    public Resultat associer(@RequestBody Association s) {
        String id = requis(s.compteId(), "Indiquez l'identifiant du compte.");
        AccountInfo info;
        try {
            info = banque.getAccount(id);
        } catch (RuntimeException e) {
            throw new IllegalStateException("La banque ne répond pas : le compte n'a pas pu être vérifié. Réessayez plus tard.");
        }
        if (info == null || !StringUtils.hasText(info.getAccountId())) {
            throw new IllegalArgumentException("Compte inconnu de la banque : vérifiez l'identifiant.");
        }
        enregistrerCompte(info.getAccountId().trim(), info.getAccountNumber());
        journal.noter(DomaineJournal.FINANCES, "Compte de l'établissement associé", info.getAccountId());
        return new Resultat("Compte vérifié et associé : " + info.getAccountId() + ".", banque());
    }

    @PostMapping("/banque/virement")
    public Resultat virement(@RequestBody Virement s) {
        String type = s.type() == null ? "" : s.type();
        if (!TYPES_VIREMENT.contains(type)) {
            throw new IllegalArgumentException("Nature du virement inconnue.");
        }
        String debit = requis(s.compteDebite(), "Indiquez le compte débité.");
        String credit = requis(s.compteCredite(), "Indiquez le compte crédité.");
        if (debit.equals(credit)) {
            throw new IllegalArgumentException("Les comptes débité et crédité doivent être différents.");
        }
        if (s.montant() == null || s.montant() < 1) {
            throw new IllegalArgumentException("Le montant doit être d'au moins 1.");
        }
        Map<String, Object> meta = StringUtils.hasText(s.libelle()) ? Map.of("description", s.libelle().trim()) : null;
        var resp = banque.processPayment(PaymentRequest.builder().type(type).debitAccountId(debit).creditAccountId(credit).amount(s.montant())
                .currency("XOF").idempotencyKey(UUID.randomUUID().toString()).metadata(meta).build());
        if (resp == null || resp.getTransactionId() == null) {
            throw new IllegalStateException("Virement refusé : " + (resp != null && resp.getMessage() != null ? resp.getMessage() : "réponse vide de la banque."));
        }
        journal.noter(DomaineJournal.FINANCES, "Virement bancaire", type + " · " + Math.round(s.montant()) + " XOF · " + debit + " → " + credit
                + " · transaction " + resp.getTransactionId());
        return new Resultat("Virement transmis (" + resp.getStatus() + ") : transaction " + resp.getTransactionId() + ".", null);
    }

    @PostMapping("/banque/paie")
    public Resultat paie(@RequestBody Paie s) {
        String etab = requis(s.etablissementId(), "Indiquez l'identifiant de l'établissement.");
        String mois = requis(s.mois(), "Choisissez le mois.");
        var resp = banque.processTeachersSalaryBulk(etab, mois);
        if (resp == null || !Boolean.TRUE.equals(resp.getSuccess())) {
            throw new IllegalStateException("Paie refusée : " + (resp != null && resp.getMessage() != null ? resp.getMessage() : "réponse vide de la banque."));
        }
        var d = resp.getData();
        var r = d == null ? null : new ResultatPaie(d.getMonth(), d.getEstablishment_name(), d.getTeachers_paid(), d.getTotal_amount_paid(),
                d.getEstablishment_new_balance(), d.getTransaction_date(), Optional.ofNullable(d.getPayments()).orElse(List.of()).stream()
                .map(p -> new LignePaie(p.getTeacher_id(), p.getTeacher_name(), p.getAccount_number(), p.getSalary(), p.getBonus(), p.getTotal_paid())).toList());
        journal.noter(DomaineJournal.FINANCES, "Paiement des salaires", mois + " · " + (r != null ? r.enseignantsPayes() + " enseignant(s), "
                + Math.round(Optional.ofNullable(r.total()).orElse(0.0)) + " XOF" : "sans détail"));
        return new Resultat(r == null ? "Paie exécutée." : "Paie exécutée : " + r.enseignantsPayes() + " enseignant(s) payé(s).", r);
    }

    @PostMapping("/banque/bourse")
    public Resultat bourse(@RequestBody Bourse s) {
        String etab = requis(s.etablissementId(), "Indiquez l'identifiant de l'établissement.");
        String eleve = requis(s.eleveId(), "Indiquez l'identifiant bancaire de l'élève.");
        String mois = requis(s.mois(), "Indiquez le mois.");
        Map<String, Object> resp = banque.processScholarshipPayment(etab, eleve, mois);
        boolean ok = resp != null && (Boolean.TRUE.equals(resp.get("success")) || Integer.valueOf(200).equals(resp.get("status")));
        if (!ok) {
            throw new IllegalStateException("Versement refusé : " + (resp == null ? "réponse vide de la banque."
                    : String.valueOf(resp.getOrDefault("message", resp.getOrDefault("error", "motif inconnu.")))));
        }
        journal.noter(DomaineJournal.FINANCES, "Versement de bourse", eleve + " · " + mois);
        return new Resultat("Bourse versée à " + eleve + " pour " + mois + ".", null);
    }

    /** Le compte de l'établissement est gardé dans les paramètres (il servait avant à la session seulement). */
    private void enregistrerCompte(String compteId, String numero) {
        var p = parametres.get();
        p.setBanqueCompteId(compteId);
        if (StringUtils.hasText(numero)) {
            p.setBanqueNumeroCompte(numero.trim());
        }
        parametres.enregistrer(p);
    }

    /** Identifiant établissement (EST…), numéro de compte (BI… ou avec tirets) ou identifiant de compte (ACC…). */
    private BalanceDTO resoudreSolde(String c) {
        String up = c.toUpperCase(Locale.ROOT);
        if (up.startsWith("EST")) {
            BalanceDTO b = essayer(() -> banque.getIntegrationEstablishmentBalanceByEstablishmentId(c));
            if (b != null) return b;
        }
        String numero = numeroDeCompte(c);
        if (numero != null) {
            BalanceDTO b = essayer(() -> banque.getIntegrationBalanceByAccountNumber(numero));
            if (b != null) return b;
        }
        return up.startsWith("ACC") ? essayer(() -> banque.getBalance(c)) : null;
    }

    private String numeroDeCompte(String c) {
        String up = c.toUpperCase(Locale.ROOT);
        if (up.startsWith("BI") || c.contains("-")) {
            return c;
        }
        if (up.startsWith("ACC")) {
            AccountInfo info = essayer(() -> banque.getAccount(c));
            return info != null && StringUtils.hasText(info.getAccountNumber()) ? info.getAccountNumber() : null;
        }
        return null;
    }

    private static <T> T essayer(java.util.function.Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String requis(String s, String message) {
        if (!StringUtils.hasText(s)) {
            throw new IllegalArgumentException(message);
        }
        return s.trim();
    }

    private static String t(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
