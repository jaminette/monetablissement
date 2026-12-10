package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EleveDTO {
    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private ClasseDTO classe;
    private String photoPath;

    // Champs hérités de Utilisateur
    private String sexe;
    private String telephone;
    private String adresse;
    private String ville;
    private String pays;
    private LocalDate dateNaissance;
    private String lieuNaissance;
    private String profession;

    // Champs spécifiques Élève
    private String matricule;
    private String nationalite;
    private String eleveCode;

    // Champs bancaires ajoutés
    private String bankAccountId;
    private String bankAccountNumber;
    private String bankStudentExternalId;
}
