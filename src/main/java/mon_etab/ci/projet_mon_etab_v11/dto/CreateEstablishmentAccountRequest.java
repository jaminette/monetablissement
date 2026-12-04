package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEstablishmentAccountRequest {
    private String establishment_id;
    private String establishment_name;
    private String director_name;
    private String address;
    private String contact;
    private String email;
    private Integer bank;         // ex: 1
    private Integer account_type; // ex: 1
    private Double initial_deposit; // ex: 1000000
}
