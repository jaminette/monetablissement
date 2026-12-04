package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.PaymentRequest;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountResponse;
import mon_etab.ci.projet_mon_etab_v11.dto.BankDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EnseignantService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AppSettingService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.SalaryPayoutService;
import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.AccountTypeDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.time.LocalDate;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.http.ResponseEntity;
import mon_etab.ci.projet_mon_etab_v11.dto.BalanceDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.AccountInfo;

@Controller
@RequestMapping("/enseignant")
@RequiredArgsConstructor
@Slf4j
public class EnseignantBanqueController {

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;


    private final EnseignantService enseignantService;
    private final BankIntegrationService bankIntegrationService;
    private final AppSettingService appSettingService;
    private final SalaryPayoutService salaryPayoutService;


    // Types de comptes (IDs fournis par la banque)
    @Value("${bank.account-type.courant.id:1}")
    private Integer accountTypeCourantId;
    @Value("${bank.account-type.courant.label:Compte courant}")
    private String accountTypeCourantLabel;

    @Value("${bank.account-type.professionnel.id:2}")
    private Integer accountTypeProId;
    @Value("${bank.account-type.professionnel.label:Compte professionnel}")
    private String accountTypeProLabel;

    @Value("${bank.account-type.epargne.id:3}")
    private Integer accountTypeEpargneId;
    @Value("${bank.account-type.epargne.label:Compte épargne}")
    private String accountTypeEpargneLabel;

    // Règles de solde initial (optionnelles, configurables par type)
    @Value("${bank.min-initial-balance.courant:0}")
    private Double minInitCourant;
    @Value("${bank.min-initial-balance.professionnel:0}")
    private Double minInitPro;
    @Value("${bank.min-initial-balance.epargne:0}")
    private Double minInitEpargne;

    // Accès API sécurisée: soit bearer direct, soit login via email/password
    @Value("${bank.api.secured.bearer:}")
    private String securedBearer;
    @Value("${bank.api.auth.email:}")
    private String authEmail;
    @Value("${bank.api.auth.password:}")
    private String authPassword;


    /** Identifiant de l'établissement auprès de la banque, pré-rempli dans le formulaire d'ouverture. */
    @org.springframework.web.bind.annotation.ModelAttribute("establishmentId")
    public String establishmentId() {
        return parametres.etablissementId();
    }

    @GetMapping("/banque")
    public String banque(Model model, Principal principal) {
        try {
            // 0) Enseignant connecté
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            model.addAttribute("enseignant", enseignant);

            // 1) Identifiants de compte connus côté app (ACC-ID) + compte établissement
            String teacherAccountId = null;
            try { teacherAccountId = (enseignant != null ? enseignant.getCompteBancaireId() : null); } catch (Exception ignored) {}
            model.addAttribute("teacherAccountId", teacherAccountId);
            model.addAttribute("schoolAccountId", parametres.compteId());

            log.info("[BANK] teacherAccountId={} (enseignantId={})", teacherAccountId, (enseignant!=null?enseignant.getId():null));

            // 2) Banques publiques
            List<BankDTO> banks = bankIntegrationService.listBanks();
            model.addAttribute("banks", banks);

            // 3) Types de comptes: API PUBLIQUE en priorité
            try {
                List<AccountTypeDTO> accountTypes = appSettingService.getPublicAccountTypes();
                if (accountTypes != null && !accountTypes.isEmpty()) {
                    model.addAttribute("accountTypes", accountTypes);
                    model.addAttribute("accountTypesSource", "PUBLIC_API");
                    log.info("[BANK] accountTypes via API publique: {} éléments", accountTypes.size());
                }
            } catch (Exception e) {
                log.warn("[BANK] Echec chargement accountTypes public: {}", e.getMessage());
            }

            // 4) Sinon API sécurisée
            if (model.getAttribute("accountTypes") == null) {
                try {
                    String token = resolveAccessToken();
                    if (token != null && !token.isBlank()) {
                        log.info("[BANK] resolveAccessToken OK ({} chars)", token.length());
                        List<AccountTypeDTO> accountTypes = appSettingService.getAccountTypes(token);
                        if (accountTypes != null && !accountTypes.isEmpty()) {
                            model.addAttribute("accountTypes", accountTypes);
                            model.addAttribute("accountTypesSource", "SECURED_API");
                            log.info("[BANK] accountTypes via API sécurisée: {} éléments", accountTypes.size());
                        }
                    } else {
                        log.warn("[BANK] resolveAccessToken a retourné un token vide - fallback config utilisé");
                    }
                } catch (Exception e) {
                    log.error("[BANK] Echec chargement accountTypes secure: {}", e.getMessage());
                }
            }

            // 5) Fallback labels/config si aucune liste dynamique
            model.addAttribute("accountTypeCourantId", accountTypeCourantId);
            model.addAttribute("accountTypeCourantLabel", accountTypeCourantLabel);
            model.addAttribute("accountTypeProId", accountTypeProId);
            model.addAttribute("accountTypeProLabel", accountTypeProLabel);
            model.addAttribute("accountTypeEpargneId", accountTypeEpargneId);
            model.addAttribute("accountTypeEpargneLabel", accountTypeEpargneLabel);
            if (model.getAttribute("accountTypesSource") == null) {
                model.addAttribute("accountTypesSource", "FALLBACK_CONFIG");
            }

            // 6) Résoudre le numéro de compte (account_number) pour l’API d’intégration
            String teacherAccountNumber = null;

            // 6.a) PRIORITÉ: numéro déjà stocké côté app
            try {
                if (enseignant != null && enseignant.getCompteBancaireId() != null && !enseignant.getCompteBancaireId().isBlank()) {
                    teacherAccountNumber = enseignant.getCompteBancaireId().trim();
                    log.info("[BANK] teacherAccountNumber (local) = {}", teacherAccountNumber);
                }
            } catch (Exception ignored) {}

            // 6.b) Sinon: résolution via personId auprès de la banque
            if (teacherAccountNumber == null || teacherAccountNumber.isBlank()) {
                try {
                    if (enseignant != null && enseignant.getId() != null) {
                        var accByPerson = bankIntegrationService.getAccountByPersonId(enseignant.getId());
                        if (accByPerson != null && accByPerson.getAccountNumber() != null && !accByPerson.getAccountNumber().isBlank()) {
                            teacherAccountNumber = accByPerson.getAccountNumber();
                            log.info("[BANK] teacherAccountNumber (via personId) = {}", teacherAccountNumber);
                            // Persister localement pour les prochains affichages
                            try {
                                enseignant.setCompteBancaireId(teacherAccountNumber);
                                if (accByPerson.getAccountId() != null && !accByPerson.getAccountId().isBlank()) {
                                    enseignant.setCompteBancaireId(accByPerson.getAccountId());
                                }
                                enseignantService.updateEnseignant(enseignant.getId(), enseignant);
                            } catch (Exception ignoredPersist) {}
                        }
                    }
                } catch (Exception e) {
                    log.warn("[BANK] getAccountByPersonId échoué: {}", e.getMessage());
                }
            }

            // 6.c) Fallback: si on a un ACC-ID uniquement, résoudre le numéro
            if (teacherAccountNumber == null || teacherAccountNumber.isBlank()) {
                if (teacherAccountId != null && !teacherAccountId.isBlank()) {
                    try {
                        var accById = bankIntegrationService.getAccount(teacherAccountId);
                        if (accById != null && accById.getAccountNumber() != null && !accById.getAccountNumber().isBlank()) {
                            teacherAccountNumber = accById.getAccountNumber();
                            log.info("[BANK] teacherAccountNumber (via accountId) = {}", teacherAccountNumber);
                            // Persister localement
                            try {
                                enseignant.setCompteBancaireId(teacherAccountNumber);
                                enseignantService.updateEnseignant(enseignant.getId(), enseignant);
                            } catch (Exception ignoredPersist) {}
                        }
                    } catch (Exception e) {
                        log.warn("[BANK] getAccount(accountId) échoué: {}", e.getMessage());
                    }
                }
            }

            model.addAttribute("teacherAccountNumber", teacherAccountNumber);

            // 7) Solde (via intégration) et Historique des salaires (via ACC-ID)
            try {
                // Solde via le numéro de compte (API d’intégration)
                if (teacherAccountNumber != null && !teacherAccountNumber.isBlank()) {
                    var balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(teacherAccountNumber);
                    model.addAttribute("teacherBalance", balance);
                }

                // Historique SALARY (si ACC-ID disponible)
                if (teacherAccountId != null && !teacherAccountId.isBlank()) {
                    var txs = bankIntegrationService.getTransactions(teacherAccountId, null, 10, null, null);
                    List<mon_etab.ci.projet_mon_etab_v11.dto.TransactionDTO> salaryTxs = (txs != null)
                            ? txs.stream()
                            .filter(t -> t != null && "SALARY".equalsIgnoreCase(t.getType()))
                            .limit(10)
                            .toList()
                            : java.util.Collections.emptyList();
                    model.addAttribute("salaryHistory", salaryTxs);
                }
            } catch (Exception e) {
                log.warn("[BANK] Impossible de charger solde/historique: {}", e.getMessage());
            }

            // 8) Salaire en attente (créé par le Dirigeant)
            try {
                if (enseignant != null && enseignant.getId() != null) {
                    SalaryPayout pending = salaryPayoutService.getPendingForTeacher(enseignant.getId());
                    model.addAttribute("pending", pending);
                    model.addAttribute("pendingAmount", pending != null ? pending.getAmount() : null);
                    model.addAttribute("pendingCurrency", pending != null ? pending.getCurrency() : "XOF");
                    model.addAttribute("pendingId", pending != null ? pending.getId() : null);
                }
            } catch (Exception e) {
                log.warn("[PAYROLL] Impossible de charger le salaire en attente: {}", e.getMessage());
            }
        } catch (Exception e) {
            model.addAttribute("error", "Erreur chargement espace bancaire: " + e.getMessage());
        }
        return "enseignant/banque";
    }

    private String resolveAccessToken() {
        if (securedBearer != null && !securedBearer.isBlank()) {
            return securedBearer;
        }
        if (authEmail != null && !authEmail.isBlank() && authPassword != null && !authPassword.isBlank()) {
            try {
                var tokenDTO = appSettingService.loginBankAccount(new mon_etab.ci.projet_mon_etab_v11.recordsDTO.LoginBankDTO(authEmail, authPassword));
                return tokenDTO != null ? tokenDTO.access() : null;
            } catch (Exception e) {
                log.error("[BANK] Echec authentification par email/mot de passe: {}", e.getMessage());
            }
        }
        return null;
    }

    @PostMapping("/banque/recevoir-salaire")
    public String recevoirSalaire(@RequestParam(value = "currency", defaultValue = "XOF") String currency,
                                   Principal principal,
                                   RedirectAttributes ra) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());
            if (enseignant == null) {
                ra.addFlashAttribute("error", "Enseignant non trouvé");
                return "redirect:/enseignant/banque";
            }

            // Utiliser le salaire en attente (créé par le Dirigeant)
            SalaryPayout pending = salaryPayoutService.getPendingForTeacher(enseignant.getId());
            if (pending == null || pending.getAmount() == null || pending.getAmount() <= 0) {
                ra.addFlashAttribute("error", "Aucun salaire en attente pour le mois courant.");
                return "redirect:/enseignant/banque";
            }
            Double amount = pending.getAmount();
            currency = pending.getCurrency() != null ? pending.getCurrency() : currency;

            String creditAccountId = null;
            try { creditAccountId = enseignant.getCompteBancaireId(); } catch (Exception ignored) {}
            if (creditAccountId == null || creditAccountId.isBlank()) {
                ra.addFlashAttribute("error", "Aucun compte bancaire enseignant n'est lié.");
                return "redirect:/enseignant/banque";
            }
            if (parametres.compteId() == null || parametres.compteId().isBlank()) {
                ra.addFlashAttribute("error", "Compte établissement non configuré.");
                return "redirect:/enseignant/banque";
            }

            // Clé d'idempotence mensuelle pour empêcher les doublons de versement du mois courant
            java.time.YearMonth ym = java.time.YearMonth.now();
            String idempotencyKey = String.format("SALARY-%s-%s", enseignant.getId(), ym);

            var req = PaymentRequest.builder()
                    .type("SALARY")
                    .debitAccountId(parametres.compteId())
                    .creditAccountId(creditAccountId)
                    .amount(amount)
                    .currency(currency)
                    .idempotencyKey(idempotencyKey)
                    .build();
            var resp = bankIntegrationService.processPayment(req);
            if (resp != null && resp.getTransactionId() != null) {
                try { salaryPayoutService.markAsPaid(pending.getId(), resp.getTransactionId()); } catch (Exception ex) { log.warn("[PAYROLL] markAsPaid échoué: {}", ex.getMessage()); }
                ra.addFlashAttribute("success", String.format("Salaire du mois %s versé: %,.0f %s — Transaction: %s", ym, amount, currency, resp.getTransactionId()));
            } else {
                ra.addFlashAttribute("error", resp != null ? resp.getMessage() : "Échec du virement de salaire");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors de l'opération: " + e.getMessage());
        }
        return "redirect:/enseignant/banque";
    }

    @PostMapping("/banque/comptes/creer")
    public String creerCompteBancaire(@RequestParam Map<String, String> params,
                                      Principal principal,
                                      RedirectAttributes ra) {
        try {
            // Validation rapide côté serveur
            String pwd = params.get("password");
            if (pwd == null || pwd.length() < 8) {
                ra.addFlashAttribute("error", "Le mot de passe doit contenir au moins 8 caractères.");
                return "redirect:/enseignant/banque";
            }

            Integer accountType = null;
            Double initialBalance = null;
            try { accountType = params.get("account_type") != null && !params.get("account_type").isBlank() ? Integer.valueOf(params.get("account_type")) : null; } catch (Exception ignored) {}
            try { initialBalance = params.get("initial_balance") != null && !params.get("initial_balance").isBlank() ? Double.valueOf(params.get("initial_balance")) : null; } catch (Exception ignored) {}

            // Règles min solde par type s'il y a une contrainte
            if (accountType != null) {
                if (accountType.equals(accountTypeCourantId) && minInitCourant != null && minInitCourant > 0 && (initialBalance == null || initialBalance < minInitCourant)) {
                    ra.addFlashAttribute("error", "Pour " + accountTypeCourantLabel + ", le solde initial minimum est de " + String.format("%.0f", minInitCourant) + " FCFA.");
                    return "redirect:/enseignant/banque";
                }
                if (accountType.equals(accountTypeProId) && minInitPro != null && minInitPro > 0 && (initialBalance == null || initialBalance < minInitPro)) {
                    ra.addFlashAttribute("error", "Pour " + accountTypeProLabel + ", le solde initial minimum est de " + String.format("%.0f", minInitPro) + " FCFA.");
                    return "redirect:/enseignant/banque";
                }
                if (accountType.equals(accountTypeEpargneId) && minInitEpargne != null && minInitEpargne > 0 && (initialBalance == null || initialBalance < minInitEpargne)) {
                    ra.addFlashAttribute("error", "Pour " + accountTypeEpargneLabel + ", le solde initial minimum est de " + String.format("%.0f", minInitEpargne) + " FCFA.");
                    return "redirect:/enseignant/banque";
                }
            }

            // Construire le payload en snake_case tel qu'attendu par l'API publique
            Map<String, Object> payload = new HashMap<>();
            payload.put("first_name", params.get("first_name"));
            payload.put("last_name", params.get("last_name"));
            String emailRaw = params.get("email");
            String emailNorm = emailRaw != null ? emailRaw.trim().toLowerCase() : null;
            payload.put("email", emailNorm);
            payload.put("phone", params.get("phone"));
            payload.put("birth_date", params.get("birth_date"));
            payload.put("birth_place", params.get("birth_place"));
            payload.put("gender", params.get("gender"));
            payload.put("id_document_type", params.get("id_document_type"));
            payload.put("id_document_number", params.get("id_document_number"));
            payload.put("address", params.get("address"));
            payload.put("city", params.get("city"));
            payload.put("country", params.get("country"));
            payload.put("profession", params.get("profession"));
            // Champs numériques
            if (params.get("monthly_income") != null && !params.get("monthly_income").isBlank()) {
                payload.put("monthly_income", Double.valueOf(params.get("monthly_income")));
            }
            if (params.get("initial_balance") != null && !params.get("initial_balance").isBlank()) {
                payload.put("initial_balance", Double.valueOf(params.get("initial_balance")));
            }
            if (params.get("bank") != null && !params.get("bank").isBlank()) {
                payload.put("bank", Long.valueOf(params.get("bank")));
            }
            if (accountType != null) {
                payload.put("account_type", accountType);
            }
            payload.put("password", params.get("password"));

            CreateAccountResponse response = bankIntegrationService.createPersonalAccountPublic(payload);
            if (response != null && response.getAccountId() != null && ("ACTIVE".equalsIgnoreCase(response.getStatus()) || "PENDING".equalsIgnoreCase(response.getStatus()))) {
                String extra = (response.getMessage() != null && !response.getMessage().isBlank()) ? (" — " + response.getMessage()) : "";
                ra.addFlashAttribute("success", "Compte créé avec succès. ID=" + response.getAccountId() + extra);
                if (principal != null) {
                    try {
                        EnseignantDTO ens = enseignantService.getEnseignantByEmail(principal.getName());
                        if (ens != null && ens.getId() != null) {
                            ens.setCompteBancaireId(response.getAccountId());
                            ens.setCompteBancaireActif(Boolean.TRUE);
                            ens.setDateCreationCompteBancaire(LocalDate.now());
                            enseignantService.updateEnseignant(ens.getId(), ens);
                        }
                    } catch (Exception ignored) {}
                }
            } else {
                String msg = response != null ? response.getMessage() : "Réponse vide";
                try {
                    if (msg != null && msg.contains("{")) {
                        int idx = msg.indexOf("{");
                        String json = msg.substring(idx);
                        ObjectMapper mapper = new ObjectMapper();
                        Map<String, Object> map = mapper.readValue(json, new TypeReference<Map<String, Object>>(){ });
                        StringBuilder sb = new StringBuilder();
                        Object message = map.get("message");
                        if (message != null) sb.append(message);
                        Object errors = map.get("errors");
                        if (errors instanceof Map<?, ?> errs) {
                            for (var entry : errs.entrySet()) {
                                sb.append(" | ").append(entry.getKey()).append(": ").append(String.valueOf(entry.getValue()));
                            }
                        }
                        msg = sb.toString();
                    }
                } catch (Exception ignored) {}

                ra.addFlashAttribute("error", "Échec de création du compte: " + msg);
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors de la création du compte: " + e.getMessage());
        }
        return "redirect:/enseignant/banque";
    }

    @GetMapping("/banque/solde")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getSoldeEnseignant(Principal principal) {
        try {
            var enseignant = enseignantService.getEnseignantByEmail(principal.getName());

            if (enseignant == null) {
                Map<String, Object> response = new HashMap<>();
                response.put("error", "Enseignant non trouvé");
                return ResponseEntity.badRequest().body(response);
            }

            // Récupérer le compte bancaire de l'enseignant via l'API d'intégration
            AccountInfo acc = null;
            try {
                acc = bankIntegrationService.getAccountByPersonId(enseignant.getId());
            } catch (Exception ignored) {
                log.warn("Impossible de récupérer le compte par personId pour l'enseignant {}", enseignant.getId());
            }

            // Fallback: si on a un compte bancaire ID mais pas de numéro
            String teacherAccountNumber = null;
            if (acc != null && acc.getAccountNumber() != null && !acc.getAccountNumber().isBlank()) {
                teacherAccountNumber = acc.getAccountNumber();
            } else {
                // Essayer avec l'ACC-ID si disponible
                String teacherAccountId = enseignant.getCompteBancaireId();
                if (teacherAccountId != null && !teacherAccountId.isBlank()) {
                    try {
                        var accById = bankIntegrationService.getAccount(teacherAccountId);
                        if (accById != null) teacherAccountNumber = accById.getAccountNumber();
                    } catch (Exception ignored) {
                        log.warn("Impossible de récupérer le compte par accountId {} pour l'enseignant {}", teacherAccountId, enseignant.getId());
                    }
                }
            }

            if (teacherAccountNumber == null || teacherAccountNumber.isBlank()) {
                Map<String, Object> response = new HashMap<>();
                response.put("error", "Aucun compte bancaire trouvé pour cet enseignant");
                return ResponseEntity.badRequest().body(response);
            }log.info("[BANK] teacherAccountId={}", enseignant.getCompteBancaireId());
            log.info("[BANK] teacherAccountNumber resolved={}", teacherAccountNumber);

            // Récupérer le solde via l'API d'intégration
            BalanceDTO balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(teacherAccountNumber);

            Map<String, Object> response = new HashMap<>();
            if (balance != null) {
                response.put("success", true);
                response.put("account_number", teacherAccountNumber);
                response.put("current_balance", balance.getBalance());
                response.put("currency", balance.getCurrency());
                response.put("last_update", balance.getUpdatedAt());
                log.info("Solde récupéré avec succès pour l'enseignant {} : {} {}",
                    enseignant.getId(), balance.getBalance(), balance.getCurrency());
            } else {
                response.put("error", "Impossible de récupérer le solde depuis l'API bancaire");
                log.warn("API bancaire a retourné un solde null pour le compte {}", teacherAccountNumber);
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Erreur lors de la récupération du solde pour l'enseignant", e);
            Map<String, Object> response = new HashMap<>();
            response.put("error", "Erreur lors de la récupération du solde: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
}
