package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private Long userId;
    private String email;
    private String nom;
    private String prenom;
    private UserRole role;
    private String message;
    private String token; // Champ ajouté pour JWT
}