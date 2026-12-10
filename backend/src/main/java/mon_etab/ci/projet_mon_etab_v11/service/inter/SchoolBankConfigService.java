package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.entity.SchoolBankConfig;

public interface SchoolBankConfigService {
    SchoolBankConfig getLatest();
    SchoolBankConfig save(SchoolBankConfig cfg);
    String getSchoolAccountIdOrNull();
    SchoolBankConfig setSchoolAccountId(String accountId);
    SchoolBankConfig setSelectedBankCode(String bankCode);
}
