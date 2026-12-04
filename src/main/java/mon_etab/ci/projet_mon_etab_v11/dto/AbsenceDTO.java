package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AbsenceDTO {
    private Long id ;
    private EleveDTO eleve;
    private CoursDTO cours;
    private LocalDate date;
    private AbsenceType type;
    private AbsenceStatus statut;
    private String motif;
    
    public void setEleveId(Long eleveId) {
        if (this.eleve == null) {
            this.eleve = new EleveDTO();
        }
        this.eleve.setId(eleveId);
    }
    
    public void setCoursId(Long coursId) {
        if (this.cours == null) {
            this.cours = new CoursDTO();
        }
        this.cours.setId(coursId);
    }
    
    public Long getEleveId() {
        return eleve != null ? eleve.getId() : null;
    }
    
    public Long getCoursId() {
        return cours != null ? cours.getId() : null;
    }
}
