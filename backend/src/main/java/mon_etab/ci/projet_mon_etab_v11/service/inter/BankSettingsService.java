package mon_etab.ci.projet_mon_etab_v11.service.inter;

public interface BankSettingsService {
    String getSelectedBankCode();
    void setSelectedBankCode(String bankCode);

    String getSchoolAccountId();
    void setSchoolAccountId(String accountId);

    String getApiKey();
    void setApiKey(String apiKey);
}
