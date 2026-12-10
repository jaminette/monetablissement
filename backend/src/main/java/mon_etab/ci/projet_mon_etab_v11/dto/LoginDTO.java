package mon_etab.ci.projet_mon_etab_v11.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter

@AllArgsConstructor

public class LoginDTO {
    private String Username;
    private String password;
    private boolean rememberMe;
}
