package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.Data;

@Data
public class LoginRequest {
    private String email;
    private String motDePasse;
    boolean rememberMe;
}