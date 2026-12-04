package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.dto.WithdrawalRequestDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Alert;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankSettingsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BankGatewayController {

    private final BankIntegrationService bankIntegrationService;
    private final BankSettingsService bankSettingsService;
    private final AlertRepository alertRepository;

    // 1) Liste des banques disponibles (proxy)
    @GetMapping("/v1/banks/")
    public List<BankDTO> listBanks() {
        return bankIntegrationService.listBanks();
    }

    // Helper: lire la config en vigueur
    @GetMapping("/bank/config")
    public Map<String, Object> getConfig() {
        Map<String, Object> res = new HashMap<>();
        res.put("selectedBankCode", bankSettingsService.getSelectedBankCode());
        res.put("schoolAccountId", bankSettingsService.getSchoolAccountId());
        return res;
    }

    // 2) Inscription de l'école auprès de la banque choisie
    // Paramètre facultatif bankCode pour fixer la banque système lors de l'inscription
    @PostMapping("/register/school")
    public ResponseEntity<?> registerSchool(@RequestParam(value = "bankCode", required = false) String bankCode,
                                            @RequestBody CreateCorporateAccountRequest request) {
        try {
            if (bankCode != null && !bankCode.isBlank()) {
                bankSettingsService.setSelectedBankCode(bankCode);
            }
            CreateAccountResponse resp = bankIntegrationService.createCorporateAccount(request);
            if (resp != null && resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                bankSettingsService.setSchoolAccountId(resp.getAccountId());
                Map<String, Object> result = new HashMap<>();
                result.put("status", resp.getStatus());
                result.put("message", resp.getMessage());
                result.put("accountId", resp.getAccountId());
                result.put("accountNumber", resp.getAccountNumber());
                result.put("selectedBankCode", bankSettingsService.getSelectedBankCode());
                return ResponseEntity.ok(result);
            }
            return ResponseEntity.badRequest().body(resp != null ? resp : Map.of("error", "Registration failed"));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 3) Inscription d'un compte personnel (élève / enseignant / parent)
    @PostMapping("/register/student")
    public ResponseEntity<?> registerStudent(@RequestBody CreateAccountRequest request) {
        try {
            CreateAccountResponse resp = bankIntegrationService.createPersonalAccount(request);
            if (resp == null) return ResponseEntity.badRequest().body(Map.of("error", "No response"));
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 4) Consultation solde
    @GetMapping("/accounts/{accountId}/balance")
    public ResponseEntity<?> getBalance(@PathVariable String accountId) {
        try {
            BalanceDTO bal = bankIntegrationService.getBalance(accountId);
            return ResponseEntity.ok(bal);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 5) Historique transactions
    @GetMapping("/accounts/{accountId}/history")
    public ResponseEntity<?> getHistory(@PathVariable String accountId,
                                        @RequestParam(value = "page", required = false) Integer page,
                                        @RequestParam(value = "size", required = false) Integer size,
                                        @RequestParam(value = "from", required = false) String from,
                                        @RequestParam(value = "to", required = false) String to) {
        try {
            List<TransactionDTO> list = bankIntegrationService.getTransactions(accountId, page, size, from, to);
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 6) Recharge compte école
    @PostMapping("/accounts/recharge")
    public ResponseEntity<?> recharge(@RequestBody RechargeRequest request) {
        try {
            String schoolAccountId = bankSettingsService.getSchoolAccountId();
            if (schoolAccountId == null || schoolAccountId.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "School account not configured"));
            }
            PaymentRequest pr = PaymentRequest.builder()
                    .type("RECHARGE")
                    .debitAccountId(request.getDebitAccountId())
                    .creditAccountId(schoolAccountId)
                    .amount(request.getAmount())
                    .currency(request.getCurrency())
                    .idempotencyKey(java.util.UUID.randomUUID().toString())
                    .metadata(request.getMetadata())
                    .build();
            PaymentResponse resp = bankIntegrationService.processPayment(pr);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 7) Transfert école -> prof (paiement salaire) ou générique
    @PostMapping("/transactions/transfer")
    public ResponseEntity<?> transfer(@RequestBody TransferRequest request) {
        try {
            PaymentRequest pr = PaymentRequest.builder()
                    .type("TRANSFER")
                    .debitAccountId(request.getFromAccountId())
                    .creditAccountId(request.getToAccountId())
                    .amount(request.getAmount())
                    .currency(request.getCurrency())
                    .idempotencyKey(java.util.UUID.randomUUID().toString())
                    .metadata(request.getMetadata())
                    .build();
            PaymentResponse resp = bankIntegrationService.processPayment(pr);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 8) Demande de retrait (prof)
    @PostMapping("/withdrawal/request")
    public ResponseEntity<?> withdrawalRequest(@RequestBody WithdrawalRequestDTO dto) {
        try {
            Alert alert = Alert.builder()
                    .type(AlertType.WITHDRAWAL_REQUEST)
                    .status(AlertStatus.PENDING)
                    .message("Demande de retrait prof " + dto.getTeacherId())
                    .parentId(null)
                    .studentId(null)
                    .transactionId(null)
                    .amount(dto.getAmount())
                    .currency(dto.getCurrency())
                    .build();
            alertRepository.save(alert);
            return ResponseEntity.ok(Map.of("id", alert.getId(), "status", alert.getStatus()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // 9) Statut retrait
    @GetMapping("/withdrawal/status/{id}")
    public ResponseEntity<?> withdrawalStatus(@PathVariable Long id) {
        return alertRepository.findById(id)
                .<ResponseEntity<?>>map(a -> ResponseEntity.ok(Map.of(
                        "id", a.getId(),
                        "status", a.getStatus(),
                        "type", a.getType(),
                        "amount", a.getAmount(),
                        "currency", a.getCurrency()
                )))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
