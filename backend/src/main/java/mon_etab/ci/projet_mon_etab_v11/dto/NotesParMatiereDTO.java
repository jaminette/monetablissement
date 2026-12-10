package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotesParMatiereDTO {

    private MatiereDTO matiere;
    private List<NoteDTO> notes;
    private Double moyenne;
    private Integer rang;
    private Integer totalEleves;
    private Trimestre trimestre;

    public String getMoyenneFormatee() {
        return moyenne != null ? String.format("%.2f", moyenne) : "-";
    }

    public String getRangFormate() {
        if (rang != null && totalEleves != null) {
            return rang + "/" + totalEleves;
        }
        return "-";
    }

    public String getClasseMoyenne() {
        if (moyenne == null) return "text-muted";
        if (moyenne >= 15) return "text-success";
        if (moyenne >= 10) return "text-warning";
        return "text-danger";
    }
}