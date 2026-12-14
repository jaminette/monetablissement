package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateTeacherAccountRequest;
import mon_etab.ci.projet_mon_etab_v11.dto.PaymentRequest;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.AccountTypeDTO;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AppSettingService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.SalaryPayoutService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Espace Enseignant (Angular) : compte salaire. Les données locales arrivent tout de suite ; le solde, l'historique
 * et les types de comptes sont demandés à part, car l'API bancaire peut être lente ou injoignable.
 */
@RestController
@RequestMapping("/web-api/enseignant/banque")
@RequiredArgsConstructor
@Slf4j
public class EnseignantBanqueWebController {

    private final EnseignantRepository enseignantRepository;
    private final BankIntegrationService banque;
    private final AppSettingService reglagesBanque;
    private final SalaryPayoutService salaires;
    private final ParametresService parametres;
    private final JournalService journal;

    @Value("${bank.account-type.courant.id:1}") private Integer typeCourantId;
    @Value("${bank.account-type.courant.label:Compte courant}") private String typeCourant;
    @Value("${bank.account-type.professionnel.id:2}") private Integer typeProId;
    @Value("${bank.account-type.professionnel.label:Compte professionnel}") private String typePro;
    @Value("${bank.account-type.epargne.id:3}") private Integer typeEpargneId;
    @Value("${bank.account-type.epargne.label:Compte épargne}") private String typeEpargne;

    public record Attente(Long id, double montant, String devise) {}
    public record Fiche(String prenom, String nom, String email, String telephone, String specialite, Double salaire) {}
    public record PageBanque(String compte, Attente salaireEnAttente, boolean compteEtablissement, Fiche fiche) {}
    public record Solde(String numero, Double solde, String devise, OffsetDateTime maj) {}
    public record Salaire(OffsetDateTime date, String libelle, String statut, Double montant, String devise) {}
    public record TypeCompte(Integer id, String nom) {}
    public record Ouverture(String prenom, String nom, String email, String telephone, String matiere, Double salaire, Double depotInitial, Integer typeCompte) {}
    public record Resultat(String message, PageBanque page) {}

    @GetMapping
    @Transactional(readOnly = true)
    public PageBanque page(Principal principal) {
        Enseignant e = moi(principal);
        Attente attente = null;
        try {
            SalaryPayout p = salaires.getPendingForTeacher(e.getId());
            if (p != null && p.getAmount() != null && p.getAmount() > 0) {
                attente = new Attente(p.getId(), p.getAmount(), p.getCurrency() != null ? p.getCurrency() : "XOF");
            }
        } catch (RuntimeException ex) {
            log.warn("[PAYROLL] Salaire en attente illisible : {}", ex.getMessage());
        }
        String compte = e.getCompteBancaireId() == null || e.getCompteBancaireId().isBlank() ? null : e.getCompteBancaireId().trim();
        return new PageBanque(compte, attente, parametres.compteId() != null && !parametres.compteId().isBlank(),
                new Fiche(e.getPrenom(), e.getNom(), e.getEmail(), e.getTelephone(), e.getSpecialite(), e.getSalaire()));
    }

    /** Solde du compte salaire ; le numéro est retrouvé auprès de la banque s'il n'est pas encore connu ici. */
    @GetMapping("/solde")
    @Transactional
    public Solde solde(Principal principal) {
        Enseignant e = moi(principal);
        String numero = e.getCompteBancaireId() == null || e.getCompteBancaireId().isBlank() ? null : e.getCompteBancaireId().trim();
        if (numero == null) {
            try {
                var acc = banque.getAccountByPersonId(e.getId());
                if (acc != null && acc.getAccountNumber() != null && !acc.getAccountNumber().isBlank()) {
                    numero = acc.getAccountNumber();
                    e.setCompteBancaireId(acc.getAccountId() != null && !acc.getAccountId().isBlank() ? acc.getAccountId() : numero);
                    enseignantRepository.save(e);
                }
            } catch (RuntimeException ex) {
                log.warn("[BANK] Compte de l'enseignant introuvable auprès de la banque : {}", ex.getMessage());
            }
        }
        if (numero == null) {
            throw new IllegalStateException("Aucun compte salaire n'est encore ouvert.");
        }
        try {
            var b = banque.getIntegrationBalanceByAccountNumber(numero);
            if (b != null) {
                return new Solde(numero, b.getBalance(), b.getCurrency(), b.getUpdatedAt());
            }
        } catch (RuntimeException ex) {
            log.warn("[BANK] Solde indisponible : {}", ex.getMessage());
        }
        throw new IllegalStateException("Solde indisponible : l'API bancaire ne répond pas.");
    }

    @GetMapping("/salaires")
    @Transactional(readOnly = true)
    public List<Salaire> salaires(Principal principal) {
        Enseignant e = moi(principal);
        if (e.getCompteBancaireId() == null || e.getCompteBancaireId().isBlank()) {
            return List.of();
        }
        try {
            var txs = banque.getTransactions(e.getCompteBancaireId().trim(), null, 10, null, null);
            return txs == null ? List.of() : txs.stream().filter(t -> t != null && "SALARY".equalsIgnoreCase(t.getType())).limit(10)
                    .map(t -> new Salaire(t.getDate(), t.getDescription() != null ? t.getDescription() : "Salaire", t.getStatus(), t.getAmount(),
                            t.getCurrency() != null ? t.getCurrency() : "XOF")).toList();
        } catch (RuntimeException ex) {
            log.warn("[BANK] Historique indisponible : {}", ex.getMessage());
            throw new IllegalStateException("Historique indisponible : l'API bancaire ne répond pas.");
        }
    }

    /** Types de comptes proposés par la banque, sinon ceux de la configuration. */
    @GetMapping("/types-comptes")
    public List<TypeCompte> typesComptes() {
        try {
            List<AccountTypeDTO> l = reglagesBanque.getPublicAccountTypes();
            if (l != null && !l.isEmpty()) {
                return l.stream().map(t -> new TypeCompte(t.id(), t.name())).toList();
            }
        } catch (RuntimeException ex) {
            log.warn("[BANK] Types de comptes indisponibles : {}", ex.getMessage());
        }
        return List.of(new TypeCompte(typeCourantId, typeCourant), new TypeCompte(typeProId, typePro), new TypeCompte(typeEpargneId, typeEpargne));
    }

    @PostMapping("/ouvrir")
    @Transactional
    public Resultat ouvrir(@RequestBody Ouverture o, Principal principal) {
        Enseignant e = moi(principal);
        if (e.getCompteBancaireId() != null && !e.getCompteBancaireId().isBlank()) {
            throw new IllegalStateException("Votre compte salaire est déjà ouvert.");
        }
        if (vide(o.prenom()) || vide(o.nom()) || vide(o.email()) || vide(o.telephone()) || vide(o.matiere())) {
            throw new IllegalArgumentException("Remplissez tous les champs.");
        }
        if (o.typeCompte() == null) {
            throw new IllegalArgumentException("Choisissez le type de compte.");
        }
        if (o.salaire() == null || o.salaire() < 0 || (o.depotInitial() != null && o.depotInitial() < 0)) {
            throw new IllegalArgumentException("Les montants ne peuvent pas être négatifs.");
        }
        var req = CreateTeacherAccountRequest.builder()
                .teacher_id("ENS-" + e.getId())
                .first_name(o.prenom().trim()).last_name(o.nom().trim())
                .email(o.email().trim().toLowerCase(Locale.ROOT)).phone(o.telephone().trim())
                .subject(o.matiere().trim()).salary(o.salaire())
                .establishment_id(parametres.etablissementId()).account_type(o.typeCompte())
                .initial_balance(o.depotInitial() != null ? o.depotInitial() : 0.0)
                .build();
        var r = banque.createTeacherAccount(req);
        boolean ok = r != null && (Boolean.TRUE.equals(r.getSuccess()) || (r.getStatus() != null && r.getStatus().toUpperCase(Locale.ROOT).contains("OK"))
                || (r.getAccountId() != null && !r.getAccountId().isBlank()));
        if (!ok) {
            throw new IllegalStateException("La banque a refusé l'ouverture du compte" + (r != null && r.getMessage() != null ? " : " + r.getMessage() : "."));
        }
        String id = r.getAccountId() != null && !r.getAccountId().isBlank() ? r.getAccountId() : r.getAccountNumber();
        if (id != null && !id.isBlank()) {
            e.setCompteBancaireId(id);
            e.setCompteBancaireActif(Boolean.TRUE);
            e.setDateCreationCompteBancaire(LocalDate.now());
            enseignantRepository.save(e);
        }
        journal.noter(DomaineJournal.FINANCES, "Ouverture du compte salaire", Objects.toString(id, "compte créé"));
        return new Resultat("Compte salaire ouvert" + (id != null ? " (" + id + ")." : "."), page(principal));
    }

    @PostMapping("/recevoir-salaire")
    @Transactional
    public Resultat recevoirSalaire(Principal principal) {
        Enseignant e = moi(principal);
        SalaryPayout p = salaires.getPendingForTeacher(e.getId());
        if (p == null || p.getAmount() == null || p.getAmount() <= 0) {
            throw new IllegalStateException("Aucun salaire en attente pour le mois courant.");
        }
        if (e.getCompteBancaireId() == null || e.getCompteBancaireId().isBlank()) {
            throw new IllegalStateException("Ouvrez d'abord votre compte salaire.");
        }
        if (parametres.compteId() == null || parametres.compteId().isBlank()) {
            throw new IllegalStateException("Le compte bancaire de l'établissement n'est pas configuré : prévenez la direction.");
        }
        YearMonth mois = YearMonth.now();
        String devise = p.getCurrency() != null ? p.getCurrency() : "XOF";
        var req = PaymentRequest.builder().type("SALARY").debitAccountId(parametres.compteId()).creditAccountId(e.getCompteBancaireId().trim())
                .amount(p.getAmount()).currency(devise)
                // Clé d'idempotence mensuelle : empêche un double versement du même mois
                .idempotencyKey(String.format("SALARY-%s-%s", e.getId(), mois)).build();
        var r = banque.processPayment(req);
        if (r == null || r.getTransactionId() == null) {
            throw new IllegalStateException(r != null && r.getMessage() != null ? r.getMessage() : "Échec du virement de salaire.");
        }
        try {
            salaires.markAsPaid(p.getId(), r.getTransactionId());
        } catch (RuntimeException ex) {
            log.warn("[PAYROLL] markAsPaid échoué : {}", ex.getMessage());
        }
        journal.noter(DomaineJournal.FINANCES, "Salaire reçu", String.format("%s : %,.0f %s, transaction %s", mois, p.getAmount(), devise, r.getTransactionId()));
        return new Resultat(String.format("Salaire de %s versé : %,.0f %s.", mois, p.getAmount(), devise), page(principal));
    }

    private Enseignant moi(Principal principal) {
        return enseignantRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux enseignants."));
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }
}
