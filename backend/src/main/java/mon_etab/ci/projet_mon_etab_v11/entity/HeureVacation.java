package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutVacation;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Séance effectuée par un vacataire : à valider par la direction, puis payée au taux horaire. */
@Entity
@Table(name = "heures_vacation", indexes = @Index(columnList = "enseignant_id, date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HeureVacation extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "enseignant_id")
    private Enseignant enseignant;

    @Column(nullable = false)
    private LocalDate date;

    /** Cours de l'emploi du temps d'origine (null : séance saisie à la main). */
    @ManyToOne
    private Cours cours;

    @ManyToOne
    private Classe classe;

    @ManyToOne
    private Matiere matiere;

    private int minutes;

    @Column(length = 160)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatutVacation statut;

    /** Montant figé à la validation (minutes × taux horaire / 60). */
    private Long montant;

    private Long tauxApplique;

    @Column(length = 120)
    private String validePar;

    private LocalDateTime valideLe;

    private LocalDateTime payeLe;

    @Column(length = 80)
    private String referencePaiement;

    private LocalDateTime creeLe;

    /** Montant figé s'il est validé, sinon estimé au taux donné. */
    public long montantAuTaux(long taux) {
        return montant != null ? montant : Math.round(minutes * taux / 60.0);
    }
}
