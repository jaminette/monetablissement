package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoursDTO {
    private Long id;
    private MatiereDTO matiere;
    private EnseignantDTO enseignant;
    private ClasseDTO classe;
    private String salle;
    private DayOfWeek jour;
    private LocalTime heureDebut;
    private int dureeEnMinutes;
    private LocalDate dateExceptionnelle;
}
