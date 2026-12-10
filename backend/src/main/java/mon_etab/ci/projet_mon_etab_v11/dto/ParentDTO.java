package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParentDTO {
    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private List<EleveDTO> enfants;

    // Champs hérités de Utilisateur
    private String sexe;
    private String telephone;
    private String adresse;
    private String ville;
    private String pays;
    private LocalDate dateNaissance;
    private String lieuNaissance;
    private String profession;

    // Champs spécifiques Parent
    private String typeDocumentIdentite;
    private String numeroDocumentIdentite;
    private String compteBancaireId;
    private Boolean compteBancaireActif;
    private LocalDate dateCreationCompteBancaire;
    private String compteBancaireNumero;
}
