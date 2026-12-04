package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.SchoolBankConfig;
import mon_etab.ci.projet_mon_etab_v11.repository.SchoolBankConfigRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankSettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BankSettingsServiceImpl implements BankSettingsService {

    private final SchoolBankConfigRepository repository;

    private SchoolBankConfig getOrCreate() {
        return repository.findTopByOrderByIdAsc().orElseGet(() -> repository.save(SchoolBankConfig.builder().build()));
    }

    @Override
    @Transactional(readOnly = true)
    public String getSelectedBankCode() {
        return repository.findTopByOrderByIdAsc().map(SchoolBankConfig::getSelectedBankCode).orElse(null);
    }

    @Override
    @Transactional
    public void setSelectedBankCode(String bankCode) {
        var cfg = getOrCreate();
        cfg.setSelectedBankCode(bankCode);
        repository.save(cfg);
    }

    @Override
    @Transactional(readOnly = true)
    public String getSchoolAccountId() {
        return repository.findTopByOrderByIdAsc().map(SchoolBankConfig::getSchoolAccountId).orElse(null);
    }

    @Override
    @Transactional
    public void setSchoolAccountId(String accountId) {
        var cfg = getOrCreate();
        cfg.setSchoolAccountId(accountId);
        repository.save(cfg);
    }

    @Override
    @Transactional(readOnly = true)
    public String getApiKey() {
        return repository.findTopByOrderByIdAsc().map(SchoolBankConfig::getApiKey).orElse(null);
    }

    @Override
    @Transactional
    public void setApiKey(String apiKey) {
        var cfg = getOrCreate();
        cfg.setApiKey(apiKey);
        repository.save(cfg);
    }
}
