package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cours extends RattacheEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private Matiere matiere;

    @ManyToOne
    private Enseignant enseignant;

    @ManyToOne
    private Classe classe;

    private String salle;

    // Jour de la semaine pour un cours récurrent
    @Enumerated(EnumType.STRING)
    private DayOfWeek jour;

    private LocalTime heureDebut;
    private int dureeEnMinutes; // durée du cours

    // Date exceptionnelle si le cours est décalé
    private LocalDate dateExceptionnelle;
}
