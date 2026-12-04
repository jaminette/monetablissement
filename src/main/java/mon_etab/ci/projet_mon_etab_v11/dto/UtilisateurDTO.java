package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UtilisateurDTO {
    private Long id;
    private String nom;
    private String prenom;
    private UserRole role;
    private String email;
    private String motDePasse;
    private String photoPath;

    private String sexe;

    // Nouveaux champs pour la banque
    private String telephone;
    private String adresse;
    private String ville;
    private String pays;
    private LocalDate dateNaissance;
    private String lieuNaissance;
    private String profession;
}
