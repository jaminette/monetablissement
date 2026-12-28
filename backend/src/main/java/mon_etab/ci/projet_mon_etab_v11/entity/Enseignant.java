package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@org.hibernate.annotations.Filter(name = Utilisateur.FILTRE, condition = Utilisateur.CONDITION, deduceAliasInjectionPoints = false,
        aliases = @org.hibernate.annotations.SqlFragmentAlias(alias = "t", table = "enseignant"))
public class Enseignant extends Utilisateur {

    private String specialite;
    private String photoPath;
    private Integer anneesExperience;
    private Double salaire;

    /** Vacataire : payé à l'heure effectuée (taux horaire), et non au salaire mensuel. */
    private Boolean vacataire;

    /** Taux horaire des vacations (FCFA). */
    private Long tauxHoraire;

    public boolean isVacataireActif() {
        return Boolean.TRUE.equals(vacataire);
    }
    private LocalDate dateEmbauche;
    private String numeroMatricule;

    // Nouveaux champs pour la banque

    private String typeDocumentIdentite; // CNI, Passeport, etc.
    private String numeroDocumentIdentite;

    // Champs pour le compte bancaire
    private String compteBancaireId; // ID du compte créé chez la banque
    private Boolean compteBancaireActif;
    private LocalDate dateCreationCompteBancaire;



    // ID unique pour la banque
    @Column(unique = true)
    private String enseignantCode; // Format: ENS2024001


    @ManyToMany
    @JoinTable(
            name = "enseignant_classe",
            joinColumns = @JoinColumn(name = "enseignant_id"),
            inverseJoinColumns = @JoinColumn(name = "classe_id")
    )
    private List<Classe> classes = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "enseignant_matiere",
            joinColumns = @JoinColumn(name = "enseignant_id"),
            inverseJoinColumns = @JoinColumn(name = "matiere_id")
    )
    private List<Matiere> matieres = new ArrayList<>();
}
