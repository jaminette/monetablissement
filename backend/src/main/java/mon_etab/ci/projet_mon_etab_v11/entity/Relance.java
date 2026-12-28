package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Trace d'une relance d'impayé adressée à la famille d'un élève. */
@Entity
@Table(name = "relances")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Relance extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Eleve eleve;

    private long montantEnRetard;

    private LocalDateTime date;

    /** « e-mail », « avis imprimé »… */
    @Column(length = 40)
    private String canal;

    @Column(length = 120)
    private String par;
}
