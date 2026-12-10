package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAccountRequest {
    private Long personId;           // ID interne de la personne
    private String personType;       // STUDENT | TEACHER | PARENT
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String address;
}
