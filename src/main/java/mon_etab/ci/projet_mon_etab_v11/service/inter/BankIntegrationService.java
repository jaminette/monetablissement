package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.*;

import java.util.List;
import java.util.Map;

public interface BankIntegrationService {
    Map<String, Object> createCustomerV1(Map<String, Object> payload);

    List<BankDTO> listBanks();
    CreateAccountResponse createCorporateAccount(CreateCorporateAccountRequest request);

    BalanceDTO getBalance(String accountId);
    List<TransactionDTO> getTransactions(String accountId, Integer page, Integer size, String from, String to);
    PaymentResponse processPayment(PaymentRequest request);
    AccountInfo getAccountByPersonId(Long personId);
    AccountInfo getAccount(String accountId);
    CreateAccountResponse createPersonalAccount(CreateAccountRequest request);

    /**
     * Création de compte personnel via l'API PUBLIQUE de la banque.
     * Le payload doit respecter la structure attendue par la banque (snake_case).
     */
    CreateAccountResponse createPersonalAccountPublic(Map<String, Object> payload);

    // API privée: création de compte pour un établissement scolaire
    CreateAccountResponse createEstablishmentAccount(CreateEstablishmentAccountRequest request);

    CreateAccountResponse createTeacherAccount(CreateTeacherAccountRequest request);

    // API privée: création de compte pour un élève (rattaché à l’établissement et géré par le parent)
    CreateAccountResponse createStudentAccount(CreateStudentAccountRequest request);

    /**
     * Solde via API d'intégration (POST) à partir du numéro de compte.
     */
    BalanceDTO getIntegrationBalanceByAccountNumber(String accountNumber);

    BalanceDTO getIntegrationEstablishmentBalanceByEstablishmentId(String establishmentId);

    /**
     * Paie des enseignants en lot (bulk) pour un établissement donné.
     * @param establishmentId ex: "EST-2025-001"
     * @param month libellé du mois, ex: "Janvier 2025"
     */
    SalaryPaymentBulkResponse processTeachersSalaryBulk(String establishmentId, String month);



    List<TransactionDTO> getIntegrationTransactionsByAccountNumber(
            String accountNumber,
            String startDate,
            String endDate,
            String transactionType,
            Integer limit
    );

   java.util.Map<String, Object> processPaymentByAccountNumberV1(
           String transactionType,
           String amount,
           String debitAccountNumber,
          String creditAccountNumber,
           String description,
           String channel,
           String reference
   );

    Map<String, Object> processTuitionPayment(
            String parentAccountNumber,
            String establishmentId,
            String studentId,
            Number amount,
            String academicYear,
            String period
    );

        Map<String, Object> processScholarshipPayment(String establishmentId, String studentId, String month);




}
