package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateStudentAccountRequest {
    private String student_id;
    private String first_name;
    private String last_name;
    private String email;
    private String class_level;
    private Double scholarship_amount;
    private String establishment_id;
    private Integer account_type;
    private Double initial_balance;
    private String parent_account_number;

    // Ajout pour aligner l'API banque sur notre identifiant interne
    private Long person_id;     // id interne de l'élève (Eleve.id)
    private String person_type; // ex: "STUDENT"
}
