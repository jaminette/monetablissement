package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RechargeRequest {
    private String debitAccountId; // compte source (ex: compte externe)
    private Double amount;
    private String currency; // ex: XOF
    private Map<String, Object> metadata;
}
