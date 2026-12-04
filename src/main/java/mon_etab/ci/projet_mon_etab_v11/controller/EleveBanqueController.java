package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.PaymentRequest;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateStudentAccountRequest;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountResponse;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AppSettingService;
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

@Controller
@RequestMapping("/eleve")
@RequiredArgsConstructor
@Slf4j
public class EleveBanqueController {

    private final EleveService eleveService;
    private final BankIntegrationService bankIntegrationService;
    private final AppSettingService appSettingService;


    @Value("${bank.parent.account-number:}")
    private String parentAccountNumberOverride;

    @Value("${bank.school.account-id:}")
    private String schoolAccountId;


    @Value("${bank.establishment.id:EST-2025-010}")
    private String establishmentId;

    @Value("${bank.establishment.account-number:}")
    private String establishmentAccountNumber;


    @GetMapping("/banque")
    public String banque(org.springframework.ui.Model model, java.security.Principal principal) {
        try {
            // 1) Élève connecté
            var eleve = eleveService.getEleveByEmail(principal.getName());
            model.addAttribute("eleve", eleve);

            // 2.b) Résolution du compte parent lié
            try {
                String parentNumberResolved = null;

                // Charger l'entité pour accéder au parent
                var eleveEntity = eleveService.getEleveEntityByEmail(principal.getName());
                if (eleveEntity != null && eleveEntity.getParent() != null) {
                    var parent = eleveEntity.getParent();
                    // 1) En BDD si déjà présent
                    try {
                        var localNum = parent.getCompteBancaireNumero(); // champ existant côté Parent
                        if (localNum != null && !localNum.isBlank()) {
                            parentNumberResolved = localNum;
                        }
                    } catch (Exception ignored) {}

                    // 2) Sinon via l’API (par personId parent)
                    if (parentNumberResolved == null || parentNumberResolved.isBlank()) {
                        try {
                            var acc = bankIntegrationService.getAccountByPersonId(parent.getId());
                            if (acc != null && acc.getAccountNumber() != null && !acc.getAccountNumber().isBlank()) {
                                parentNumberResolved = acc.getAccountNumber();
                                // Option: persister côté parent pour les prochains affichages
                                // parent.setCompteBancaireNumero(parentNumberResolved);
                                // parentService.updateParent(...); // si vous avez le service
                            }
                        } catch (Exception ignored) {}
                    }
                }

                // Remplacer/écraser la valeur côté modèle pour le template et le modal
                if (parentNumberResolved != null && !parentNumberResolved.isBlank()) {
                    model.addAttribute("parentAccountNumber", parentNumberResolved);
                }
            } catch (Exception ignored) {}

            // 2) Données de contexte
            model.addAttribute("schoolAccountId", schoolAccountId);
            model.addAttribute("establishmentId", establishmentId);
            model.addAttribute("parentAccountNumber", parentAccountNumberOverride);
            model.addAttribute("establishmentAccountNumber", establishmentAccountNumber);

            // 2.a) Solde et transactions établissement (inchangé)
            if (establishmentAccountNumber == null || establishmentAccountNumber.isBlank()) {
                model.addAttribute("establishmentNotConfigured", true);
            } else {
                try {
                    var etabBalance = bankIntegrationService.getIntegrationBalanceByAccountNumber(establishmentAccountNumber);
                    model.addAttribute("establishmentBalance", etabBalance);
                } catch (Exception ex) {
                    model.addAttribute("establishmentBalance", null);
                    model.addAttribute("establishmentWarning", "Solde établissement indisponible: " + ex.getMessage());
                }
                try {
                    var etabTx = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                            establishmentAccountNumber, null, null, null, 20);
                    model.addAttribute("establishmentTransactions", etabTx);
                } catch (Exception ex) {
                    model.addAttribute("establishmentTransactions", java.util.Collections.emptyList());
                }
            }

// 3) Résoudre le numéro de compte ÉTUDIANT depuis les champs locaux (pas de lookup personId)
            String studentAccountId = null;
            String studentAccountNumber = null;
            try {
                if (eleve != null) {
                    studentAccountId = eleve.getBankAccountId();
                    studentAccountNumber = eleve.getBankAccountNumber();
                }
            } catch (Exception ignored) {}
            model.addAttribute("studentAccountId", studentAccountId);

// 3.a si on n'a pas de numéro, mais on a un accountId: interroger l'API compte
            if ((studentAccountNumber == null || studentAccountNumber.isBlank())
                    && studentAccountId != null && !studentAccountId.isBlank()) {
                try {
                    var accById = bankIntegrationService.getAccount(studentAccountId);
                    if (accById != null && accById.getAccountNumber() != null && !accById.getAccountNumber().isBlank()) {
                        studentAccountNumber = accById.getAccountNumber();
                        // Option: persister localement le numéro pour éviter un nouvel appel
                        try {
                            eleve.setBankAccountNumber(studentAccountNumber);
                            eleveService.updateEleve(eleve.getId(), eleve); // adaptez si votre service a une autre signature
                        } catch (Exception ignored) {}
                    }
                } catch (Exception ignored) {}
            }

            model.addAttribute("studentAccountNumber", studentAccountNumber);

            // 4) Solde & Historique bourses — UNIQUEMENT si compte étudiant résolu
            try {
                if (studentAccountNumber != null && !studentAccountNumber.isBlank()) {
                    var studentBalance = bankIntegrationService.getIntegrationBalanceByAccountNumber(studentAccountNumber);
                    model.addAttribute("studentBalance", studentBalance);

                    var txs = bankIntegrationService.getIntegrationTransactionsByAccountNumber(
                            studentAccountNumber, null, null, "SCHOLARSHIP", 30);
                    if (txs == null) txs = java.util.Collections.emptyList();
                    var scholarshipTxs = txs.stream()
                            .filter(t -> t != null && "SCHOLARSHIP".equalsIgnoreCase(t.getType()))
                            .toList();
                    model.addAttribute("scholarshipHistory", scholarshipTxs);
                } else {
                    // Compte élève absent: pas de solde
                    model.addAttribute("studentAccountMissing", true);
                    model.addAttribute("studentBalance", null);
                    model.addAttribute("scholarshipHistory", java.util.Collections.emptyList());
                }
            } catch (Exception e) {
                model.addAttribute("scholarshipError", "Impossible de récupérer le solde/transactions: " + e.getMessage());
            }

            // 5) Types de comptes publics (pour création de compte élève)
            try {
                var accountTypes = appSettingService.getPublicAccountTypes();
                model.addAttribute("accountTypes", accountTypes != null ? accountTypes : java.util.Collections.emptyList());
            } catch (Exception ex) {
                model.addAttribute("accountTypes", java.util.Collections.emptyList());
            }

        } catch (Exception e) {
            model.addAttribute("error", "Erreur chargement espace bancaire: " + e.getMessage());
        }
        return "eleve/banque";
    }
    @PostMapping("/banque/recevoir-bourse")
    public String recevoirBourse(@RequestParam("amount") Double amount,
                                 @RequestParam(value = "currency", defaultValue = "XOF") String currency,
                                 Principal principal,
                                 RedirectAttributes ra) {
        try {
            var eleve = eleveService.getEleveByEmail(principal.getName());
            if (eleve == null) {
                ra.addFlashAttribute("error", "Élève non trouvé");
                return "redirect:/eleve/banque";
            }

            // En attente: récupération du compte bancaire élève depuis l'entité/DTO
            String creditAccountId = null; // TODO: eleve.getCompteBancaireId()
            if (creditAccountId == null || creditAccountId.isBlank()) {
                ra.addFlashAttribute("error", "Aucun compte bancaire élève n'est lié.");
                return "redirect:/eleve/banque";
            }
            if (schoolAccountId == null || schoolAccountId.isBlank()) {
                ra.addFlashAttribute("error", "Compte établissement non configuré.");
                return "redirect:/eleve/banque";
            }
            var req = PaymentRequest.builder()
                    .type("SCHOLARSHIP")
                    .debitAccountId(schoolAccountId)
                    .creditAccountId(creditAccountId)
                    .amount(amount)
                    .currency(currency)
                    .idempotencyKey(UUID.randomUUID().toString())
                    .build();
            var resp = bankIntegrationService.processPayment(req);
            if (resp != null && resp.getTransactionId() != null) {
                ra.addFlashAttribute("success", "Bourse envoyée (" + resp.getStatus() + ") - Transaction: " + resp.getTransactionId());
            } else {
                ra.addFlashAttribute("error", resp != null ? resp.getMessage() : "Échec du virement de bourse");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors de l'opération: " + e.getMessage());
        }
        return "redirect:/eleve/banque";
    }

    @PostMapping("/banque/etudiants/creer-compte")
    public String creerCompteEtudiant(@RequestParam("student_id") String studentId,
                                      @RequestParam("first_name") String firstName,
                                      @RequestParam("last_name") String lastName,
                                      @RequestParam("email") String email,
                                      @RequestParam("class_level") String classLevel,
                                      @RequestParam("scholarship_amount") Double scholarshipAmount,
                                      @RequestParam("establishment_id") String establishment,
                                      @RequestParam("account_type") Integer accountType,
                                      @RequestParam(value = "initial_balance", defaultValue = "0") Double initialBalance,
                                      @RequestParam("parent_account_number") String parentAccountNumber,
                                      java.security.Principal principal,
                                      RedirectAttributes ra) {
        try {
            // 0) Élève connecté (pour person_id + persistance locale)
            var eleveDTO = eleveService.getEleveByEmail(principal.getName());
            Long personId = (eleveDTO != null ? eleveDTO.getId() : null);

            // 1) Si le champ est vide: tenter de résoudre le compte parent lié (BDD -> API)
            if (parentAccountNumber == null || parentAccountNumber.isBlank()) {
                try {
                    var eleveEntity = eleveService.getEleveEntityByEmail(principal.getName());
                    if (eleveEntity != null && eleveEntity.getParent() != null) {
                        var parent = eleveEntity.getParent();
                        String resolved = null;

                        // 1.a BDD si présent
                        try { resolved = parent.getCompteBancaireNumero(); } catch (Exception ignored) {}

                        // 1.b API (par personId parent) si pas en BDD
                        if (resolved == null || resolved.isBlank()) {
                            try {
                                var acc = bankIntegrationService.getAccountByPersonId(parent.getId());
                                if (acc != null && acc.getAccountNumber() != null && !acc.getAccountNumber().isBlank()) {
                                    resolved = acc.getAccountNumber();
                                }
                            } catch (Exception ignored) {}
                        }

                        if (resolved != null && !resolved.isBlank()) {
                            parentAccountNumber = resolved; // injecter dans la requête de création
                        }
                    }
                } catch (Exception ignored) {}
            }

            // 2) Nettoyage: trim + suppression de tous les espaces/onglets
            String parentAccountNumberSanitized = parentAccountNumber;
            if (parentAccountNumberSanitized != null) {
                parentAccountNumberSanitized = parentAccountNumberSanitized.trim().replaceAll("\\s+", "");
            }

            // 3) Validation N° parent: si saisi, vérifier qu'il existe/est actif
            boolean parentOk = false;
            if (parentAccountNumberSanitized != null && !parentAccountNumberSanitized.isBlank()) {
                try {
                    var bal = bankIntegrationService.getIntegrationBalanceByAccountNumber(parentAccountNumberSanitized);
                    parentOk = (bal != null);
                } catch (Exception ignored) {}
            }

            // 4) Fallback: si le N° saisi est invalide, tenter celui du parent lié (BDD -> API)
            if (!parentOk) {
                try {
                    var eleveEntity = eleveService.getEleveEntityByEmail(principal.getName());
                    if (eleveEntity != null && eleveEntity.getParent() != null) {
                        var parent = eleveEntity.getParent();
                        String resolved = null;

                        // BDD
                        try { resolved = parent.getCompteBancaireNumero(); } catch (Exception ignored) {}

                        // API
                        if (resolved == null || resolved.isBlank()) {
                            try {
                                var acc = bankIntegrationService.getAccountByPersonId(parent.getId());
                                if (acc != null && acc.getAccountNumber() != null && !acc.getAccountNumber().isBlank()) {
                                    resolved = acc.getAccountNumber();
                                }
                            } catch (Exception ignored) {}
                        }

                        // Vérifier activité
                        if (resolved != null && !resolved.isBlank()) {
                            try {
                                var bal2 = bankIntegrationService.getIntegrationBalanceByAccountNumber(resolved);
                                if (bal2 != null) {
                                    parentAccountNumberSanitized = resolved;
                                    parentOk = true;
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                } catch (Exception ignored) {}
            }

            // 5) Toujours invalide -> message clair
            if (!parentOk) {
                ra.addFlashAttribute("error",
                        "N° de compte parent invalide ou inactif. Vérifiez le compte parent dans le système bancaire, puis réessayez.");
                return "redirect:/eleve/banque";
            }

            // 6) Construire la requête API
            var req = CreateStudentAccountRequest.builder()
                    .student_id(studentId)
                    .first_name(firstName)
                    .last_name(lastName)
                    .email(email != null ? email.trim().toLowerCase() : null)
                    .class_level(classLevel)
                    .scholarship_amount(scholarshipAmount)
                    .establishment_id(establishmentId)
                    .account_type(accountType)
                    .initial_balance(initialBalance)
                    .parent_account_number(parentAccountNumberSanitized)  // valeur nettoyée et validée
                    .person_id(personId)      // facultatif côté API banque
                    .person_type("STUDENT")
                    .build();

            // 7) Appel API création compte élève
            var resp = bankIntegrationService.createStudentAccount(req);
            if (resp != null && (Boolean.TRUE.equals(resp.getSuccess())
                    || (resp.getStatus() != null && resp.getStatus().toUpperCase().contains("OK"))
                    || (resp.getAccountId() != null && !resp.getAccountId().isBlank()))) {

                ra.addFlashAttribute("success", "Compte élève créé avec succès"
                        + (resp.getAccountId() != null ? " (" + resp.getAccountId() + ")" : ""));

                // 8) Persister localement: student_id externe + ID/Number du compte élève
                if (eleveDTO != null) {
                    if (studentId != null && !studentId.isBlank()) {
                        eleveDTO.setBankStudentExternalId(studentId.trim());
                    }
                    if (resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                        eleveDTO.setBankAccountId(resp.getAccountId());
                    }
                    try {
                        var accInfo = (resp.getAccountId() != null && !resp.getAccountId().isBlank())
                                ? bankIntegrationService.getAccount(resp.getAccountId())
                                : null;
                        if (accInfo != null && accInfo.getAccountNumber() != null && !accInfo.getAccountNumber().isBlank()) {
                            eleveDTO.setBankAccountNumber(accInfo.getAccountNumber());
                        }
                    } catch (Exception ignored) {}
                    eleveService.updateEleve(eleveDTO.getId(), eleveDTO);
                }
            } else {
                String msg = resp != null ? resp.getMessage() : "Réponse vide de l’API";
                ra.addFlashAttribute("error", "Échec de création du compte élève: " + msg);
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur: " + e.getMessage());
        }
        return "redirect:/eleve/banque";
    }


    @GetMapping("/banque/solde")
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> soldeEleveJson(java.security.Principal principal) {
        try {
            var eleve = eleveService.getEleveByEmail(principal.getName());
            if (eleve == null) return org.springframework.http.ResponseEntity.badRequest().body(java.util.Map.of("error","Élève non trouvé"));

            Long personId = eleve.getId();
            var acc = bankIntegrationService.getAccountByPersonId(personId);
            if (acc == null || acc.getAccountNumber() == null || acc.getAccountNumber().isBlank()) {
                return org.springframework.http.ResponseEntity.badRequest().body(java.util.Map.of(
                        "personId", personId,
                        "error", "Aucun compte trouvé pour ce personId"
                ));
            }
            log.debug("[ELEVE][BANK] personId=" + (eleve!=null?eleve.getId():null));
            log.debug("[ELEVE][BANK] endpoint account-by-person configuré correctement ?");

            var bal = bankIntegrationService.getIntegrationBalanceByAccountNumber(acc.getAccountNumber());
            return org.springframework.http.ResponseEntity.ok(java.util.Map.of(
                    "personId", personId,
                    "account_number", acc.getAccountNumber(),
                    "balance", bal != null ? bal.getBalance() : null,
                    "currency", bal != null ? bal.getCurrency() : null
            ));
        } catch (Exception e) {
            return org.springframework.http.ResponseEntity.internalServerError().body(java.util.Map.of("error", e.getMessage()));
        }
    }
}
