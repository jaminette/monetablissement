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
public class TransferRequest {
    private String fromAccountId; // compte débit
    private String toAccountId;   // compte crédit
    private Double amount;
    private String currency; // ex: XOF
    private Map<String, Object> metadata;
}
