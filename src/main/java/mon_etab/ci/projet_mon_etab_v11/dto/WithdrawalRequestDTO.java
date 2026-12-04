package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WithdrawalRequestDTO {
    private Long teacherId;
    private Double amount;
    private String currency; // ex: XOF
    private String targetAccountId; // optionnel, sinon utiliser compte prof lié
}
