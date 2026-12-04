package mon_etab.ci.projet_mon_etab_v11.dto;
import lombok.Data;

@Data
public class SalaryPaymentBulkResponse {
    private Boolean success;
    private String message;
    private SalaryPaymentBulkDataDTO data;
}