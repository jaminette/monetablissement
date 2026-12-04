package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCorporateAccountRequest {
    private String entityName; // Nom de l'entité (école)
    private String address;
    private String email;
    private String phone;
    private String bankId; // Identifiant de la banque sélectionnée
    private String country; // optionnel
    private String city;    // optionnel
}
