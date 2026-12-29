package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutEtablissement;

import java.time.LocalDateTime;

/**
 * Établissement client de la plateforme Smart Academy. Toutes les autres données (élèves, classes, notes,
 * paiements…) lui sont rattachées par la colonne {@code etablissement_id} (voir {@link RattacheEtablissement}).
 * Cette table-ci n'est rattachée à aucun établissement : seul l'administrateur de la plateforme la gère.
 */
@Entity
@Table(name = "etablissements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Etablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nom;

    /** Identifiant court et unique (lettres, chiffres, tirets), par exemple « lycee-moderne-cocody ». */
    @Column(nullable = false, unique = true, length = 60)
    private String code;

    private String ville;
    private String pays;
    private String telephone;
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutEtablissement statut = StatutEtablissement.ACTIF;

    @Column(length = 300)
    private String motifSuspension;

    private LocalDateTime suspenduLe;

    private LocalDateTime creeLe;

    /** Notes internes de la plateforme (suivi commercial, contacts) : jamais montrées à l'établissement. */
    @Column(length = 4000)
    private String notesInternes;

    @PrePersist
    void dater() {
        if (creeLe == null) {
            creeLe = LocalDateTime.now();
        }
        if (statut == null) {
            statut = StatutEtablissement.ACTIF;
        }
    }

    public boolean isActif() {
        return statut != StatutEtablissement.SUSPENDU;
    }
}
