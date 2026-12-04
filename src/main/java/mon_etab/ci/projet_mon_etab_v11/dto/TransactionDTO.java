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
public class TransactionDTO {
    private String id;
    private String type; // TUITION, SALARY, SCHOLARSHIP, TRANSFER
    private Double amount;
    private String currency;
    private OffsetDateTime date;
    private String status; // PENDING, SUCCESS, FAILED
    private String description;
    private String debitAccountId;
    private String creditAccountId;
}
