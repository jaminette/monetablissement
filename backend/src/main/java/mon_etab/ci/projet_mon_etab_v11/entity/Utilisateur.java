package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.experimental.SuperBuilder;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;

import java.time.LocalDate;

/**
 * Compte de la plateforme. Rattaché à un établissement comme les autres données, mais par un filtre Hibernate
 * et non par {@code @TenantId} : avec l'héritage JOINED, Hibernate 6.6 place tout critère sur la table
 * {@code utilisateur} d'une jointure vers une sous-classe (ex. scolarité → élève) sans ajouter cette table à la
 * jointure (SQL invalide). Le filtre est donc posé sur chaque sous-classe, sur sa propre table, par une
 * sous-requête sur {@code utilisateur} ({@link #CONDITION}) : il vaut pour les requêtes, les jointures et les
 * chargements par identifiant. Plateforme (0) : aucun filtre.
 * <p>
 * Les requêtes sur {@code Utilisateur} lui-même ne sont pas filtrées : voir {@code UtilisateurRepository}.
 */
@Entity
@Inheritance(strategy = InheritanceType.JOINED) // Héritage JPA
@org.hibernate.annotations.FilterDef(name = Utilisateur.FILTRE, autoEnabled = true, applyToLoadByKey = true,
        parameters = @org.hibernate.annotations.ParamDef(name = "idEtab", type = Long.class,
                resolver = mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.Parametre.class))
@Getter
@Setter
@NoArgsConstructor      // obligatoire pour JPA
@AllArgsConstructor
@SuperBuilder
public abstract class Utilisateur {

    public static final String FILTRE = "filtreComptes";
    /** Condition du filtre, sur la table de la sous-classe (alias {@code t}). */
    public static final String CONDITION = "(:idEtab = 0 or {t}.id in (select u.id from utilisateur u where u.etablissement_id = :idEtab))";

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

    /** Établissement du compte ; 0 pour l'administrateur de la plateforme. Rempli à la création. */
    @Column(name = "etablissement_id")
    private Long etablissementId;

    @PrePersist
    void rattacher() {
        if (etablissementId == null) {
            etablissementId = mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.pourEnregistrement();
        }
    }

    public boolean isDoubleAuthActive() {
        return Boolean.TRUE.equals(doubleAuth);
    }
}
