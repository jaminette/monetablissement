package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.NatureIncident;
import mon_etab.ci.projet_mon_etab_v11.enums.Sanction;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Incident de discipline signalé par un membre de l'équipe, puis traité par la direction. */
@Entity
@Table(name = "incidents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Incident extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Eleve eleve;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NatureIncident nature;

    @Column(length = 1000)
    private String description;

    @ManyToOne
    private Utilisateur signalePar;

    private LocalDateTime signaleLe;

    /** Null tant que la direction n'a pas statué. */
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Sanction sanction;

    /** Précision : durée de l'exclusion, nombre d'heures de consigne… */
    @Column(length = 120)
    private String detailSanction;

    @Column(length = 120)
    private String traitePar;

    private LocalDateTime traiteLe;

    public boolean isTraite() {
        return sanction != null;
    }
}
