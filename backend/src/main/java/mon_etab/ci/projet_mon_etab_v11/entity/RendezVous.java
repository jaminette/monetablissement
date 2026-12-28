package mon_etab.ci.projet_mon_etab_v11.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import mon_etab.ci.projet_mon_etab_v11.enums.RendezVousStatut;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class RendezVous extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private Parent parent;

    @ManyToOne
    private Enseignant enseignant;

    private LocalDateTime dateHeure;

    @Column(length = 500)
    private String motif;

    @Enumerated(EnumType.STRING)
    private RendezVousStatut statut;
}
