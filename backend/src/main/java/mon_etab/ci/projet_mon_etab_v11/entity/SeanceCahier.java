package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Entrée du cahier de textes : ce qui a été fait en classe et le travail à faire. */
@Entity
@Table(name = "cahier_textes", indexes = @Index(columnList = "classe_id, date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SeanceCahier extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "classe_id")
    private Classe classe;

    @ManyToOne(optional = false)
    private Matiere matiere;

    @ManyToOne(optional = false)
    private Enseignant enseignant;

    @Column(nullable = false)
    private LocalDate date;

    /** Contenu de la séance (titre de la leçon, notions vues). */
    @Column(length = 2000)
    private String contenu;

    /** Travail à faire. */
    @Column(length = 2000)
    private String travail;

    /** Date à laquelle le travail est attendu. */
    private LocalDate pourLe;

    private LocalDateTime creeLe;
}
