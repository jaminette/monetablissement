package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankListResponseDTO {
    private Integer count;
    private String next;
    private String previous;
    private List<BankItemDTO> results;
}
