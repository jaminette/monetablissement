package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountResponse;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ParentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;
import java.util.HashMap;
import java.util.Map;
import mon_etab.ci.projet_mon_etab_v11.repository.AlertRepository;




@Controller
@RequestMapping("/parent/banque")
@RequiredArgsConstructor
@Slf4j
public class ParentBanqueAccountController {

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;


    private final BankIntegrationService bankIntegrationService;
    private final ParentService parentService;
    private final AlertRepository alertRepository;
    private final EleveService eleveService;


    @Value("${bank.academic-year:2025}")
    private String defaultAcademicYear;

    @Value("${bank.period:1}")
    private String defaultPeriod;


    @Value("${bank.parent.account-number:}")
    private String parentAccountNumberOverride;

    // Création de compte parent via API publique (POST)
    @PostMapping("/comptes/creer")
    public String creerCompteParent(@RequestParam("first_name") String firstName,
                                    @RequestParam("last_name") String lastName,
                                    @RequestParam("email") String email,
                                    @RequestParam("phone") String phone,
                                    @RequestParam("birth_date") String birthDate,
                                    @RequestParam("birth_place") String birthPlace,
                                    @RequestParam("gender") String gender,
                                    @RequestParam("id_document_type") String idDocumentType,
                                    @RequestParam("id_document_number") String idDocumentNumber,
                                    @RequestParam("address") String address,
                                    @RequestParam("city") String city,
                                    @RequestParam("country") String country,
                                    @RequestParam("profession") String profession,
                                    @RequestParam("monthly_income") Double monthlyIncome,
                                    @RequestParam("bank") Integer bank,
                                    @RequestParam("account_type") Integer accountType,
                                    @RequestParam("initial_balance") Double initialBalance,
                                    @RequestParam("password") String password,
                                    Principal principal,
                                    RedirectAttributes ra) {
        try {
            // 1) Construire le payload attendu par l’API publique
            Map<String, Object> payload = new HashMap<>();
            payload.put("first_name", firstName);
            payload.put("last_name", lastName);
            payload.put("email", email != null ? email.trim().toLowerCase() : null);
            payload.put("phone", phone);
            payload.put("birth_date", birthDate);
            payload.put("birth_place", birthPlace);
            payload.put("gender", gender);
            payload.put("id_document_type", idDocumentType);
            payload.put("id_document_number", idDocumentNumber);
            payload.put("address", address);
            payload.put("city", city);
            payload.put("country", country);
            payload.put("profession", profession);
            payload.put("monthly_income", monthlyIncome);
            payload.put("bank", bank);
            payload.put("account_type", accountType);
            payload.put("initial_balance", initialBalance);
            payload.put("password", password);

            // 2) Appeler l’API publique
            CreateAccountResponse resp = bankIntegrationService.createPersonalAccountPublic(payload);

            // 3) Log détaillé de la réponse
            log.debug("[DBG] createPersonalAccountPublic -> success=" + (resp != null ? resp.getSuccess() : null)
                    + " status=" + (resp != null ? resp.getStatus() : null)
                    + " accountId=" + (resp != null ? resp.getAccountId() : null)
                    + " accountNumber=" + (resp != null ? resp.getAccountNumber() : null)
                    + " message=" + (resp != null ? resp.getMessage() : null));

            // 4) Déterminer si la création est considérée comme OK
            boolean creationOk = resp != null && (
                    Boolean.TRUE.equals(resp.getSuccess())
                            || (resp.getStatus() != null && resp.getStatus().toUpperCase().contains("OK"))
                            || (resp.getAccountId() != null && !resp.getAccountId().isBlank())
            );

           // Avertir si succès mais aucun identifiant n'a été renvoyé
            if ((resp.getAccountId() == null || resp.getAccountId().isBlank())
                    && (resp.getAccountNumber() == null || resp.getAccountNumber().isBlank())) {
                ra.addFlashAttribute("warn",
                        "Compte bancaire créé à la banque, mais aucun identifiant n'a été renvoyé. Le lien local sera effectué dès synchronisation.");
            }

// 5) Lier le compte créé au parent connecté (persistance locale)
            try {
                if (principal != null) {
                    var parent = parentService.getParentByEmail(principal.getName()); // même clé que pour l’affichage
                    if (parent == null) {
                        log.warn("[ERR] Parent introuvable pour principal=" + principal.getName());
                        ra.addFlashAttribute("warn", "Compte créé à la banque, mais parent introuvable localement.");
                    } else {
                        // Sauvegarder l'accountId si fourni
                        if (resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                            parent.setCompteBancaireId(resp.getAccountId());
                        }
                        // Sauvegarder le numéro de compte (cas API publique)
                        if (resp.getAccountNumber() != null && !resp.getAccountNumber().isBlank()) {
                            parent.setCompteBancaireNumero(resp.getAccountNumber());
                        }

                        parent.setCompteBancaireActif(Boolean.TRUE);
                        parent.setDateCreationCompteBancaire(java.time.LocalDate.now());
                        parentService.updateParent(parent.getId(), parent);

                        // Relecture et log
                        var after = parentService.getParentByEmail(principal.getName());
                        log.debug("[DBG] Parent mis à jour avec accountId=" + after.getCompteBancaireId()
                                + " accountNumber=" + after.getCompteBancaireNumero());
                    }
                } else {
                    log.debug("[DBG] Principal null: impossible de lier localement.");
                    ra.addFlashAttribute("warn", "Compte créé, mais utilisateur non identifié pour le lien local.");
                }
            } catch (Exception persistEx) {
                log.warn("[ERR] Échec de liaison locale du compte parent -> " + persistEx.getMessage());
                ra.addFlashAttribute("warn", "Compte créé, mais lien local non enregistré: " + persistEx.getMessage());
            } {
                // 6) Gestion claire des erreurs renvoyées par la banque
                String msg = resp != null ? resp.getMessage() : "Réponse vide de l’API";
                String normalized = msg != null ? msg.toLowerCase() : "";
                if (normalized.contains("duplicate") && normalized.contains("email") && normalized.contains("exists")) {
                    ra.addFlashAttribute("error", "Cet email est déjà utilisé auprès de la banque. Détail: " + msg);
                } else {
                    ra.addFlashAttribute("error", "Échec de création du compte parent: " + msg);
                }
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur inattendue: " + e.getMessage());
        }
        return "redirect:/parent/banque";
    }


    @PostMapping("/banque/payer-inscription")
    public String payerInscription(@RequestParam("enfantId") Long enfantId,
                                   @RequestParam("montant") Double montant,
                                   @RequestParam(value = "description", defaultValue = "Frais d'inscription") String description,
                                   @RequestParam(value = "academicYear", required = false) String academicYearParam,
                                   @RequestParam(value = "period", required = false) String periodParam,
                                   @RequestParam(value = "debitAccountNumber", required = false) String debitFromForm,
                                   Principal principal,
                                   RedirectAttributes ra) {
        try {
            // 1) Parent courant
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null) {
                ra.addFlashAttribute("error", "Parent non trouvé.");
                return "redirect:/parent/banque";
            }

            // 2) Validation des entrées
            if (enfantId == null || enfantId <= 0) {
                ra.addFlashAttribute("error", "Veuillez sélectionner un enfant.");
                return "redirect:/parent/banque";
            }
            if (montant == null || montant <= 0d) {
                ra.addFlashAttribute("error", "Montant invalide.");
                return "redirect:/parent/banque";
            }

            // 2.b) Élève + student_id aligné avec la création
            mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO eleve;
            try {
                eleve = eleveService.getEleveById(enfantId);
            } catch (Exception e) {
                ra.addFlashAttribute("error", "Élève introuvable (id=" + enfantId + ").");
                return "redirect:/parent/banque";
            }

            String studentExternalId;
            if (eleve != null) {
                if (eleve.getBankStudentExternalId() != null && !eleve.getBankStudentExternalId().isBlank()) {
                    studentExternalId = eleve.getBankStudentExternalId().trim();
                } else if (eleve.getEleveCode() != null && !eleve.getEleveCode().isBlank()) {
                    studentExternalId = eleve.getEleveCode().trim();
                } else if (eleve.getMatricule() != null && !eleve.getMatricule().isBlank()) {
                    studentExternalId = eleve.getMatricule().trim();
                } else {
                    studentExternalId = "ETU-" + eleve.getId(); // dernier recours
                }
            } else {
                studentExternalId = "ETU-" + enfantId; // fallback ultime
            }
            studentExternalId = (studentExternalId != null) ? studentExternalId.trim() : null;

            // 3) Résoudre le numéro de compte parent (débit)
            String debitAccountNumber = parent.getCompteBancaireNumero();

            if ((debitAccountNumber == null || debitAccountNumber.isBlank())
                    && debitFromForm != null && !debitFromForm.isBlank()) {
                debitAccountNumber = debitFromForm.trim();
            }

            // Fallback: numéro parent configuré si rien en base
            if ((debitAccountNumber == null || debitAccountNumber.isBlank())
                    && parentAccountNumberOverride != null && !parentAccountNumberOverride.isBlank()) {
                debitAccountNumber = parentAccountNumberOverride;
                ra.addFlashAttribute("warning", "Aucun compte parent lié trouvé, utilisation du numéro configuré (fallback).");
            }

            // Auto-liaison via API puis persistance locale
            if (debitAccountNumber == null || debitAccountNumber.isBlank()) {
                try {
                    var accInfo = bankIntegrationService.getAccountByPersonId(parent.getId());
                    if (accInfo != null && accInfo.getAccountNumber() != null && !accInfo.getAccountNumber().isBlank()) {
                        debitAccountNumber = accInfo.getAccountNumber();
                        parent.setCompteBancaireNumero(debitAccountNumber);
                        parent.setCompteBancaireId(accInfo.getAccountId());
                        parent.setDateCreationCompteBancaire(java.time.LocalDate.now());
                        parentService.updateParent(parent.getId(), parent);
                        ra.addFlashAttribute("success", "Compte parent auto-lié depuis la banque.");
                    }
                } catch (Exception ignored) {}
            }

            // Nettoyage du N° compte parent
            if (debitAccountNumber != null) {
                debitAccountNumber = debitAccountNumber.trim().replaceAll("\\s+", "");
            }
            if (debitAccountNumber == null || debitAccountNumber.isBlank()) {
                ra.addFlashAttribute("error", "Aucun compte bancaire parent n'est lié.");
                return "redirect:/parent/banque";
            }

            // Etablissement (doit matcher la création)
            if (parametres.etablissementId() == null || parametres.etablissementId().isBlank()) {
                ra.addFlashAttribute("error", "Identifiant d'établissement non configuré (bank.establishment.id).");
                return "redirect:/parent/banque";
            }

            // 4) Paramètres académiques (formats souvent attendus: 2025, 1)
            String academicYear = (academicYearParam != null && !academicYearParam.isBlank())
                    ? academicYearParam : this.defaultAcademicYear;   // champ @Value existant dans la classe
            String period = (periodParam != null && !periodParam.isBlank())
                    ? periodParam : this.defaultPeriod;               // champ @Value existant dans la classe

            // 5) Debug avant appel
            log.debug("[PAY][DBG] parent=" + debitAccountNumber
                    + " est=" + parametres.etablissementId()
                    + " student_id=" + studentExternalId
                    + " year=" + academicYear
                    + " period=" + period);

            // 6) Appel API d’intégration: tuition-payment
            var result = bankIntegrationService.processTuitionPayment(
                    debitAccountNumber,                       // parent_account_number
                    parametres.etablissementId(),                    // establishment_id (identique à la création)
                    studentExternalId,                        // student_id (identique à la création)
                    java.math.BigDecimal.valueOf(montant),    // amount
                    academicYear,                             // academic_year
                    period                                    // period
            );

            // 7) Interprétation du résultat
            boolean ok = false;
            if (result != null) {
                Object success = result.get("success");
                Object status = result.get("status");
                ok = Boolean.TRUE.equals(success)
                        || (status instanceof Number && ((Number) status).intValue() >= 200 && ((Number) status).intValue() < 300)
                        || (status instanceof String && status.toString().startsWith("2"))
                        || result.containsKey("id")
                        || result.containsKey("transaction_id")
                        || result.containsKey("reference");
            }

            if (ok) {
                String txId = "";
                if (result != null) {
                    Object v = result.get("id");
                    if (v == null) v = result.get("transaction_id");
                    if (v == null) v = result.get("reference");
                    txId = v != null ? v.toString() : "";
                }

                // 8) Alerte PENDING pour le Dirigeant
                try {
                    mon_etab.ci.projet_mon_etab_v11.entity.Alert alert =
                            mon_etab.ci.projet_mon_etab_v11.entity.Alert.builder()
                                    .type(mon_etab.ci.projet_mon_etab_v11.enums.AlertType.TUITION_PAYMENT)
                                    .status(mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus.PENDING)
                                    .message(description + " • Année: " + academicYear + " • Période: " + period)
                                    .studentId(enfantId)
                                    .parentId(parent.getId())
                                    .transactionId(txId)
                                    .amount(montant)
                                    .currency("XOF")
                                    .build();
                    alertRepository.save(alert);
                } catch (Exception e) {
                    log.warn("[WARN] Impossible d'enregistrer l'alerte inscription: " + e.getMessage());
                }

                ra.addFlashAttribute("success",
                        "Paiement d'inscription envoyé pour l'enfant #" + enfantId
                                + (txId.isBlank() ? "" : (" • Transaction: " + txId)));
            } else {
                String msg = "Échec de l'opération";
                if (result != null) {
                    if (result.get("error") != null) msg = result.get("error").toString();
                    else if (result.get("message") != null) msg = result.get("message").toString();
                }
                ra.addFlashAttribute("error", "Échec du paiement d'inscription: " + msg);
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors du paiement: " + e.getMessage());
        }
        return "redirect:/parent/banque";
    }




    @GetMapping("/solde")
    public String voirSoldeParent(org.springframework.ui.Model model,
                                  java.security.Principal principal,
                                  org.springframework.web.servlet.mvc.support.RedirectAttributes ra) {
        try {
            var parent = parentService.getParentByEmail(principal.getName());
            if (parent == null) {
                ra.addFlashAttribute("error", "Parent non trouvé.");
                return "redirect:/parent/banque";
            }

            // 1) Numéro de compte depuis la BDD
            String accountNumber = parent.getCompteBancaireNumero();

            // 2) Fallback: résolution via API banque par personId
            if (accountNumber == null || accountNumber.isBlank()) {
                var acc = bankIntegrationService.getAccountByPersonId(parent.getId());
                if (acc != null && acc.getAccountNumber() != null && !acc.getAccountNumber().isBlank()) {
                    accountNumber = acc.getAccountNumber();
                    // Option: persister localement pour ne pas ré-appeler la prochaine fois
                    parent.setCompteBancaireNumero(accountNumber);
                    parent.setCompteBancaireId(acc.getAccountId());
                    parent.setDateCreationCompteBancaire(java.time.LocalDate.now());
                    parentService.updateParent(parent.getId(), parent);
                }
            }

            if (accountNumber == null || accountNumber.isBlank()) {
                ra.addFlashAttribute("error", "Aucun compte bancaire parent n'est lié.");
                return "redirect:/parent/banque";
            }

            // 3) Appel API intégration: solde par numéro de compte
            mon_etab.ci.projet_mon_etab_v11.dto.BalanceDTO balance =
                    bankIntegrationService.getIntegrationBalanceByAccountNumber(accountNumber);

            // 4) Mettre au modèle pour la vue
            model.addAttribute("balance", balance);
            model.addAttribute("parentAccountNumber", accountNumber);

        } catch (Exception e) {
            model.addAttribute("error", "Erreur lors de la récupération du solde: " + e.getMessage());
        }
        // Retournez le template parent (à adapter au vôtre)
        return "parent/banque";
    }
}
