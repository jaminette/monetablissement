package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.BankDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AppSettingService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;
import java.util.List;

@ControllerAdvice(assignableTypes = ParentMvcController.class)
@RequiredArgsConstructor
public class ParentBanqueModelAttributes {

    private final BankIntegrationService bankIntegrationService;
    private final AppSettingService appSettingService;

    @ModelAttribute("banks")
    public List<BankDTO> banks() {
        try {
            var list = bankIntegrationService.listBanks();
            return list != null ? list : Collections.emptyList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @ModelAttribute("accountTypes")
    public List<?> accountTypes() {
        try {
            var list = appSettingService.getPublicAccountTypes();
            return list != null ? list : Collections.emptyList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
