package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.SchoolBankConfig;
import mon_etab.ci.projet_mon_etab_v11.repository.SchoolBankConfigRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.SchoolBankConfigService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class SchoolBankConfigServiceImpl implements SchoolBankConfigService {

    private final SchoolBankConfigRepository repo;

    @Value("${bank.school.account-id:}")
    private String schoolAccountIdProp;

    @Override
    public SchoolBankConfig getLatest() {
        return repo.findLatest().orElse(null);
    }

    @Override
    public SchoolBankConfig save(SchoolBankConfig cfg) {
        return repo.save(cfg);
    }

    @Override
    public String getSchoolAccountIdOrNull() {
        // 1) Propriété Spring si définie
        if (schoolAccountIdProp != null && !schoolAccountIdProp.isBlank()) {
            return schoolAccountIdProp;
        }
        // 2) Sinon DB
        SchoolBankConfig latest = getLatest();
        return latest != null ? latest.getSchoolAccountId() : null;
    }

    @Override
    public SchoolBankConfig setSchoolAccountId(String accountId) {
        SchoolBankConfig cfg = getLatest();
        if (cfg == null) {
            cfg = SchoolBankConfig.builder().build();
        }
        cfg.setSchoolAccountId(accountId);
        return repo.save(cfg);
    }

    @Override
    public SchoolBankConfig setSelectedBankCode(String bankCode) {
        SchoolBankConfig cfg = getLatest();
        if (cfg == null) {
            cfg = SchoolBankConfig.builder().build();
        }
        cfg.setSelectedBankCode(bankCode);
        return repo.save(cfg);
    }
}
