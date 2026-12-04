package mon_etab.ci.projet_mon_etab_v11.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateBankAccountRequest {

    private String email;

    @JsonProperty("first_name")
    private String firstName;

    @JsonProperty("last_name")
    private String lastName;

    private String password;
    private String phone;
    private String address;
    private String city;
    private String country;

    @JsonProperty("birth_date")
    private String birthDate; // Format: "2000-01-15"

    @JsonProperty("birth_place")
    private String birthPlace;

    private String gender; // "M" ou "F"
    private String profession;

    @JsonProperty("id_document_type")
    private String idDocumentType;

    @JsonProperty("id_document_number")
    private String idDocumentNumber;

    @JsonProperty("school_id")
    private String schoolId;

    @JsonProperty("user_type")
    private String userType; // "PARENT" ou "TEACHER"

    // ID spécifique selon le type
    @JsonProperty("parent_id")
    private String parentId; // Pour les parents

    @JsonProperty("teacher_id")
    private String teacherId; // Pour les enseignants
}
