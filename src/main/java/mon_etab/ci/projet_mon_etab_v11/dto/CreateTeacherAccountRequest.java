package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CreateTeacherAccountRequest {
    private String teacher_id;
    private String first_name;
    private String last_name;
    private String email;
    private String phone;
    private String subject;
    private Double salary;
    private String establishment_id;
    private Integer account_type;
    private Double initial_balance;
}