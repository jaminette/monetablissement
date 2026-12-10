package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.experimental.SuperBuilder;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;

import java.time.LocalDate;

@Entity
@Inheritance(strategy = InheritanceType.JOINED) // Héritage JPA
@Getter
@Setter
@NoArgsConstructor      // obligatoire pour JPA
@AllArgsConstructor
@SuperBuilder
public abstract class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nom;
    private String prenom;
    private String email;
    private String motDePasse;
    private String sexe;

    // Nouveaux champs pour la banque
    private String telephone;
    private String adresse;
    private String ville;
    private String pays;
    private LocalDate dateNaissance;
    private String lieuNaissance;
    private String profession;

    @Enumerated(EnumType.STRING)
    private UserRole role;

    /** Double authentification : un code envoyé par e-mail est demandé à chaque connexion. */
    @Column(name = "double_auth")
    private Boolean doubleAuth;

    public boolean isDoubleAuthActive() {
        return Boolean.TRUE.equals(doubleAuth);
    }
}
