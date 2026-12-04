package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnseignantDTO {
    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private String telephone;
    private String sexe;
    private String adresse;
    private String ville;
    private String pays;
    private LocalDate dateNaissance;
    private String lieuNaissance;
    private String profession;
    private String specialite;
    private String photoPath;

    private Integer anneesExperience;
    private Double salaire;
    private LocalDate dateEmbauche;
    private String numeroMatricule;

    // Nouveaux champs pour la banque

    private String typeDocumentIdentite; // CNI, Passeport, etc.
    private String numeroDocumentIdentite;

    // Champs pour le compte bancaire
    private String compteBancaireId; // ID du compte créé chez la banque
    private Boolean compteBancaireActif;
    private LocalDate dateCreationCompteBancaire;
    private List<ClasseDTO> classes;
    private List<MatiereDTO> matieres;
}
