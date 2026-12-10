package mon_etab.ci.projet_mon_etab_v11.service.inter;

import com.fasterxml.jackson.core.JsonProcessingException;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.BankAccountDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.BankDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.LoginBankDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.TokenBankDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.AccountTypeDTO;

import java.util.List;

public interface AppSettingService {
    void openBankAccount();
    TokenBankDTO loginBankAccount(LoginBankDTO loginBankDTO) throws JsonProcessingException;
    List<BankDTO> getBanks(String accessToken);
    boolean checkExistingBankAccount(String accessToken, String email);

    BankAccountDTO openBankAccount(BankAccountDTO request, String accessToken);

    /**
     * Récupère la liste des types de compte (API sécurisée) via Bearer token.
     */
    List<AccountTypeDTO> getAccountTypes(String accessToken);

    /**
     * Récupère la liste des types de compte depuis l'API PUBLIQUE (sans authentification).
     */
    List<AccountTypeDTO> getPublicAccountTypes();
}
