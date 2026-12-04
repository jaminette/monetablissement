package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/** Paramètres de l'établissement (une seule ligne), modifiables par la direction. */
@Entity
@Table(name = "parametres_etablissement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParametresEtablissement {

    @Id
    private Long id;

    // Identité
    private String nom;
    private String sigle;
    private String adresse;
    private String ville;
    private String pays;
    private String telephone;
    private String email;
    private String siteWeb;

    @Enumerated(EnumType.STRING)
    private mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement typeEtablissement;

    // Année scolaire
    private String anneeScolaire;
    private String devise;
    private Double fraisInscription;

    // Banque
    private String banqueEtablissementId;
    private String banqueCompteId;
    private String banqueNumeroCompte;

    private OffsetDateTime modifieLe;

    @PrePersist
    @PreUpdate
    void horodater() {
        modifieLe = OffsetDateTime.now();
    }
}
