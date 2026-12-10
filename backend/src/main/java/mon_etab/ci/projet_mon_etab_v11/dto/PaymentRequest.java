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
public class PaymentRequest {
    private String type; // TUITION, SALARY, SCHOLARSHIP, TRANSFER
    private String debitAccountId;
    private String creditAccountId;
    private Double amount;
    private String currency; // e.g., XOF
    private String idempotencyKey;
    private Map<String, Object> metadata; // optionnel
}
