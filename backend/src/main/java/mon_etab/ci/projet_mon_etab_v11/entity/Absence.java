package mon_etab.ci.projet_mon_etab_v11.entity;


import jakarta.persistence.Entity;
import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;

import java.time.LocalDate;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Absence extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    private Eleve eleve;

    private LocalDate date;

    @ManyToOne
    private Cours cours;

    private String motif;

    @Enumerated(EnumType.STRING)
    private AbsenceType type; // ABSENCE ou RETARD

    @Enumerated(EnumType.STRING)
    private AbsenceStatus statut; // JUSTIFIEE ou NON_JUSTIFIEE
}
