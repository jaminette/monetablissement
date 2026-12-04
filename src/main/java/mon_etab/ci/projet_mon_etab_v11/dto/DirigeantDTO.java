package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DirigeantDTO {
    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private String motDePasse;
}
