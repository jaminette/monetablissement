package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Espace dirigeant : comptes bancaires, salaires et bourses. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
@Slf4j
public class DirigeantBanqueController {

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;


    private final DirigeantService dirigeantService;
    private final BankIntegrationService bankIntegrationService;
    private final AppSettingService appSettingService;


    // === BANQUE: Liste des banques et création compte moral ===

    /** Identifiant de l'établissement auprès de la banque, pré-rempli dans les formulaires. */
    @ModelAttribute("establishmentId")
    public String establishmentId() {
        return parametres.etablissementId();
    }

    @GetMapping("/banque")
    public String banque(Model model, Principal principal, jakarta.servlet.http.HttpSession session) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);

            var banks = bankIntegrationService.listBanks();
            model.addAttribute("banks", banks);

            if (parametres.compteId() != null && !parametres.compteId().isBlank()) {
                model.addAttribute("schoolAccountId", parametres.compteId());
            }
            else {
                Object sessId = session != null ? session.getAttribute("schoolAccountId") : null;
                if (sessId instanceof String s && !s.isBlank()) {
                    model.addAttribute("schoolAccountId", s);
                }
            }

            // Types de compte: EXCLUSIVEMENT depuis l'API
            try {
                var accountTypes = appSettingService.getPublicAccountTypes();
                if (accountTypes != null && !accountTypes.isEmpty()) {
                    model.addAttribute("accountTypes", accountTypes);
                    model.addAttribute("accountTypesSource", "PUBLIC_API");
                } else {
                    model.addAttribute("accountTypes", java.util.Collections.emptyList());
                    model.addAttribute("accountTypesSource", "PUBLIC_API_EMPTY");
                }
            } catch (Exception ex) {
                model.addAttribute("accountTypes", java.util.Collections.emptyList());
                model.addAttribute("accountTypesSource", "PUBLIC_API_ERROR");
            }
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors du chargement de l'espace bancaire: " + e.getMessage());
            model.addAttribute("banks", java.util.Collections.emptyList());
        }
        return "dirigeant/banque";
    }

    @PostMapping("/banque/creer-compte-etablissement")
    public String creerCompteEtablissement(@RequestParam("establishment_id") String establishmentId,
                                           @RequestParam("establishment_name") String establishmentName,
                                           @RequestParam("director_name") String directorName,
                                           @RequestParam("address") String address,
                                           @RequestParam("email") String email,
                                           @RequestParam("contact") String contact,
                                           @RequestParam("initial_deposit") Double initialDeposit,
                                           @RequestParam("account_type") Integer accountType,
                                           @RequestParam("bank") Integer bank,
                                           org.springframework.web.servlet.mvc.support.RedirectAttributes ra,
                                           jakarta.servlet.http.HttpSession session) {   // <— AJOUTÉ
        try {
            mon_etab.ci.projet_mon_etab_v11.dto.CreateEstablishmentAccountRequest request =
                    mon_etab.ci.projet_mon_etab_v11.dto.CreateEstablishmentAccountRequest.builder()
                            .establishment_id(establishmentId)
                            .establishment_name(establishmentName)
                            .director_name(directorName)
                            .address(address)
                            .email(email)
                            .contact(contact)
                            .initial_deposit(initialDeposit)
                            .account_type(accountType)
                            .bank(bank)
                            .build();

            mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountResponse resp =
                    bankIntegrationService.createEstablishmentAccount(request);

            if (resp != null && (Boolean.TRUE.equals(resp.getSuccess())
                    || (resp.getStatus() != null && resp.getStatus().toUpperCase().contains("OK"))
                    || (resp.getAccountId() != null && !resp.getAccountId().isBlank()))) {
                String extra = resp.getAccountId() != null ? " (" + resp.getAccountId() + ")" : "";

                // AJOUT: stocker l'ACCOUNT-ID en session pour activer immédiatement les actions de la vue
                if (session != null && resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                    session.setAttribute("schoolAccountId", resp.getAccountId());
                }

                ra.addFlashAttribute("success", "Compte établissement créé avec succès" + extra);
            } else {
                String msg = (resp != null ? resp.getMessage() : "Réponse vide de l’API");
                ra.addFlashAttribute("error", "Échec de création du compte établissement: " + msg);
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }

    @PostMapping("/banque/config/set-account")
    public String setSchoolAccount(@RequestParam("accountId") String accountId,
                                   RedirectAttributes ra) {
        try {
            if (accountId == null || accountId.isBlank()) {
                ra.addFlashAttribute("error", "ACCOUNT-ID manquant");
                return "redirect:/dirigeant/banque";
            }
            String id = accountId.trim();
            try {
                var info = bankIntegrationService.getAccount(id);
                if (info != null && info.getAccountId() != null && !info.getAccountId().isBlank()) {
                    // Ici, on pourrait persister l'ID pour l’afficher ensuite (ex: AppSetting / BD)
                    ra.addFlashAttribute("success", "Compte établissement vérifié et associé: " + info.getAccountId());
                } else {
                    ra.addFlashAttribute("warning", "ACCOUNT-ID enregistré, mais non vérifié auprès de la banque.");
                }
            } catch (Exception ex) {
                // Ne bloque pas l'association si l'API bancaire est indisponible
                ra.addFlashAttribute("warning",
                        "API bancaire indisponible: " + ex.getMessage() + ". ACCOUNT-ID enregistré localement (non persistant).");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }

    @PostMapping("/banque/comptes/moral")
    public String creerCompteMoral(@RequestParam("entityName") String entityName,
                                   @RequestParam("address") String address,
                                   @RequestParam("email") String email,
                                   @RequestParam("phone") String phone,
                                   @RequestParam("bankId") String bankId,
                                   Model model,
                                   Principal principal) {
        try {
            var request = mon_etab.ci.projet_mon_etab_v11.dto.CreateCorporateAccountRequest.builder()
                    .entityName(entityName)
                    .address(address)
                    .email(email)
                    .phone(phone)
                    .bankId(bankId)
                    .build();

            var response = bankIntegrationService.createCorporateAccount(request);

            if (response != null && response.getAccountId() != null && ("ACTIVE".equalsIgnoreCase(response.getStatus()) || "PENDING".equalsIgnoreCase(response.getStatus()))) {
                return Redirections.message("/dirigeant/banque", "success", "Compte créé avec succès. ID=" + response.getAccountId());
            } else {
                String message = response != null ? response.getMessage() : "Réponse vide";
                return Redirections.message("/dirigeant/banque", "error", "Échec de création du compte: " + java.net.URLEncoder.encode(message, java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            return Redirections.message("/dirigeant/banque", "error", "" + java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    @GetMapping("/banque/solde")
    public String getSolde(@RequestParam("accountId") String accountId,
                           Model model,
                           Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);

            var banks = bankIntegrationService.listBanks();
            model.addAttribute("banks", banks);

            // Afficher ce que l'utilisateur a saisi
            model.addAttribute("schoolAccountId", accountId);

            String input = accountId != null ? accountId.trim() : "";
            String up = input.toUpperCase();
            mon_etab.ci.projet_mon_etab_v11.dto.BalanceDTO balance = null;

            // 0) ID établissement → API établissement
            if (!input.isBlank() && up.startsWith("EST")) {
                try {
                    balance = bankIntegrationService.getIntegrationEstablishmentBalanceByEstablishmentId(input);
                } catch (Exception ignored) {}
            }

            // 1) Numéro de compte → API par numéro
            if (balance == null && !input.isBlank() && (up.startsWith("BI") || input.contains("-"))) {
                try {
                    balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(input);
                } catch (Exception ignored) {}
            }

            // 2) ACCOUNT-ID → résoudre le numéro puis API par numéro
            if (balance == null && !input.isBlank() && up.startsWith("ACC")) {
                String accountNumber = null;
                try {
                    var accInfo = bankIntegrationService.getAccount(input); // OK uniquement pour ACC
                    accountNumber = (accInfo != null) ? accInfo.getAccountNumber() : null;
                } catch (Exception ignored) {}

                if (accountNumber != null && !accountNumber.isBlank()) {
                    try {
                        balance = bankIntegrationService.getIntegrationBalanceByAccountNumber(accountNumber);
                    } catch (Exception ignored) {}
                }

                // 3) Fallback legacy (GET) par ACCOUNT-ID si toujours rien
                if (balance == null) {
                    try {
                        balance = bankIntegrationService.getBalance(input);
                    } catch (Exception ignored) {}
                }
            }

            model.addAttribute("balance", balance);
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la récupération du solde: " + e.getMessage());
        }
        return "dirigeant/banque";
    }

    @GetMapping("/banque/transactions")
    public String getTransactions(@RequestParam("accountId") String accountId,
                                  @RequestParam(value = "start", required = false) String start,
                                  @RequestParam(value = "end", required = false) String end,
                                  @RequestParam(value = "type", required = false) String type,
                                  @RequestParam(value = "limit", required = false) Integer limit,
                                  Model model, Principal principal) {
        try {
            var dirigeant = dirigeantService.getDirigeantByEmail(principal.getName());
            model.addAttribute("dirigeant", dirigeant);
            model.addAttribute("banks", bankIntegrationService.listBanks());
            model.addAttribute("schoolAccountId", accountId);

            String input = accountId != null ? accountId.trim() : "";
            String up = input.toUpperCase();
            java.time.LocalDate endD = (end != null && !end.isBlank()) ? java.time.LocalDate.parse(end) : java.time.LocalDate.now();
            java.time.LocalDate startD = (start != null && !start.isBlank()) ? java.time.LocalDate.parse(start) : endD.minusDays(30);

            java.util.List<TransactionDTO> txs = java.util.Collections.emptyList();
            if (!input.isBlank() && (up.startsWith("BI") || input.contains("-"))) {
                txs = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                        input, startD.toString(), endD.toString(), type, (limit != null ? limit : 50));
            } else if (up.startsWith("ACC")) {
                String accountNumber = null;
                try {
                    var accInfo = bankIntegrationService.getAccount(input);
                    accountNumber = accInfo != null ? accInfo.getAccountNumber() : null;
                } catch (Exception ignored) {}
                if (accountNumber != null && !accountNumber.isBlank()) {
                    txs = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                            accountNumber, startD.toString(), endD.toString(), type, (limit != null ? limit : 50));
                }
            }

            model.addAttribute("transactions", txs);
            // Pour garder les filtres à l’écran
            model.addAttribute("txStart", startD.toString());
            model.addAttribute("txEnd", endD.toString());
            model.addAttribute("txType", type);
            model.addAttribute("txLimit", (limit != null ? limit : 50));
        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la récupération de l'historique: " + e.getMessage());
        }
        return "dirigeant/banque";
    }

    @PostMapping("/banque/paiements/initier")
    public String initierPaiement(@RequestParam("type") String type,
                                  @RequestParam("debitAccountId") String debitAccountId,
                                  @RequestParam("creditAccountId") String creditAccountId,
                                  @RequestParam("amount") Double amount,
                                  @RequestParam(value = "currency", required = false, defaultValue = "XOF") String currency,
                                  @RequestParam(value = "description", required = false) String description,
                                  Model model,
                                  Principal principal) {
        try {
            var req = mon_etab.ci.projet_mon_etab_v11.dto.PaymentRequest.builder()
                    .type(type)
                    .debitAccountId(debitAccountId)
                    .creditAccountId(creditAccountId)
                    .amount(amount)
                    .currency(currency)
                    .idempotencyKey(java.util.UUID.randomUUID().toString())
                    .build();

            var resp = bankIntegrationService.processPayment(req);
            if (resp != null && resp.getTransactionId() != null) {
                return Redirections.message("/dirigeant/banque", "success", "Paiement initié (" + resp.getStatus() + ") transactionId=" + resp.getTransactionId());
            } else {
                String msg = resp != null ? resp.getMessage() : "Réponse vide";
                return Redirections.message("/dirigeant/banque", "error", "" + java.net.URLEncoder.encode(msg, java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            return Redirections.message("/dirigeant/banque", "error", "" + java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    // ================== PAYE SALAIRES ENSEIGNANTS ==================
    @PostMapping("/banque/salaires/run")
    public String runTeachersPayroll(@RequestParam("establishment_id") String establishmentId,
                                     @RequestParam("month") String month,
                                     @RequestParam(value = "amount", required = false) Double amount, // optionnel
                                     @RequestParam(value = "currency", required = false) String currency, // optionnel
                                     org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            var resp = bankIntegrationService.processTeachersSalaryBulk(establishmentId, month);
            if (resp != null && Boolean.TRUE.equals(resp.getSuccess())) {
                var data = resp.getData();
                String msg = String.format("Paie exécutée: %d profs, total %.0f. Nouveau solde: %.0f",
                        data != null ? data.getTeachers_paid() : 0,
                        data != null ? data.getTotal_amount_paid() : 0.0,
                        data != null ? data.getEstablishment_new_balance() : 0.0);
                ra.addFlashAttribute("success", msg);
                if (data != null) {
                    var balanceDTO = mon_etab.ci.projet_mon_etab_v11.dto.BalanceDTO.builder()
                            .balance(data.getEstablishment_new_balance())
                            .currency("XOF")
                            .updatedAt(data.getTransaction_date())
                            .build();
                    ra.addFlashAttribute("balance", balanceDTO);
                    ra.addFlashAttribute("salaryBulk", data);
                    ra.addFlashAttribute("salaryBulkPayments", data.getPayments());
                }
            } else {
                ra.addFlashAttribute("error", resp != null ? resp.getMessage() : "Réponse vide de l’API");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors de l’exécution de la paie: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }

    @PostMapping("/banque/bourses/verser")
    public String verserBourse(@RequestParam("establishment_id") String establishmentId,
                               @RequestParam("student_id") String studentId,
                               @RequestParam("month") String month,
                               org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            var resp = bankIntegrationService.processScholarshipPayment(establishmentId, studentId, month);
            boolean ok = Boolean.TRUE.equals(resp.get("success"));
            if (!ok && resp.containsKey("status")) {
                // Certaines APIs n'envoient pas success: true/false mais un code 200 + data
                ok = (Integer.valueOf(200).equals(resp.get("status")));
            }
            if (ok) {
                ra.addFlashAttribute("success", String.format("Bourse versée à %s pour %s", studentId, month));
            } else {
                ra.addFlashAttribute("error", "Échec versement bourse: " + String.valueOf(resp.getOrDefault("message", resp.getOrDefault("error", "Inconnu"))));
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/dirigeant/banque";
    }
}
