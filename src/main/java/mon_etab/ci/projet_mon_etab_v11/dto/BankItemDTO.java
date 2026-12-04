package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankItemDTO {
    private Long id;
    private String name;
    private String bank_code;
    private String address;
    private String city;
    private String phone;
    private String email;
    private String website;
    private Boolean is_active;
    private OffsetDateTime created_at;
    private String customers_count;
    private String agencies_count;
}
