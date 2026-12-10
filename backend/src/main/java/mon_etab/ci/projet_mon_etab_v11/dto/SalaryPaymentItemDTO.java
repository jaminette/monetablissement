package mon_etab.ci.projet_mon_etab_v11.dto;
import lombok.Data;

@Data
public class SalaryPaymentItemDTO {
    private String teacher_id;
    private String teacher_name;
    private String account_number;
    private Double salary;
    private Double bonus;
    private Double total_paid;
    private String transaction_number;
    private Double new_balance;
}