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
public class ParametresEtablissement extends RattacheEtablissement {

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
    /** Direction régionale de l'éducation (DRENA en Côte d'Ivoire), imprimée sur la carte scolaire. */
    private String directionRegionale;
    /** Code officiel de l'établissement attribué par le ministère. */
    private String codeEtablissement;

    @Enumerated(EnumType.STRING)
    private mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement typeEtablissement;

    // Vitrine publique (/e/<code>)
    /** Logo (chemin relatif dans app.uploads.dir, ex. « logos/xxx.png »). */
    private String logoPath;
    /** Phrase d'accroche sous le nom. */
    @Column(length = 200)
    private String accroche;
    /** Présentation de l'établissement (paragraphes séparés par une ligne vide). */
    @Column(length = 4000)
    private String presentation;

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
