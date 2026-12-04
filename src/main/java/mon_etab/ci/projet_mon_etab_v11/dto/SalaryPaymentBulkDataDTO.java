package mon_etab.ci.projet_mon_etab_v11.dto;
import lombok.Data;
import java.time.OffsetDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
@Data
public class SalaryPaymentBulkDataDTO {
    private String establishment_id;
    private String establishment_name;
    private String month;
    private Integer teachers_paid;
    @JsonAlias({"total_salaries_paid", "total_amount_paid"})
    private Double total_amount_paid;
    private Double establishment_new_balance;
    private List<SalaryPaymentItemDTO> payments;
    private OffsetDateTime transaction_date;
}