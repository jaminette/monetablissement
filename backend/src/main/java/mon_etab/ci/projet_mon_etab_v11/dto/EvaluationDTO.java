package mon_etab.ci.projet_mon_etab_v11.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.entity.Evaluation;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluationDTO {
    
    private Long id;
    
    private String typeNote; // "Note 1", "Note 2", etc.
    
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateEvaluation;
    
    private Integer dureeMinutes;
    
    private String description;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dateAnnonce;
    
    private Evaluation.StatutEvaluation statut;
    
    private Boolean visible;
    
    // Relations
    private EnseignantDTO enseignant;
    private ClasseDTO classe;
    private MatiereDTO matiere;
    
    // Données calculées pour l'affichage
    private boolean passee;
    private boolean doitEtreMasquee;
    private long nbNotesASaisir;
    private long nbNotesSaisies;
    private long nbAbsents;
    
    // Méthodes utilitaires pour l'affichage
    public String getStatutAffichage() {
        if (statut != null) {
            return statut.getLibelle();
        }
        return "Non défini";
    }
    
    public String getDureeAffichage() {
        if (dureeMinutes == null) return "Non définie";
        
        int heures = dureeMinutes / 60;
        int minutes = dureeMinutes % 60;
        
        if (heures > 0) {
            return heures + "h" + (minutes > 0 ? String.format("%02d", minutes) : "");
        } else {
            return minutes + " min";
        }
    }
    
    // Méthode helper pour les controllers
    public void setEnseignantId(Long enseignantId) {
        if (this.enseignant == null) {
            this.enseignant = new EnseignantDTO();
        }
        this.enseignant.setId(enseignantId);
    }
    
    public Long getEnseignantId() {
        return this.enseignant != null ? this.enseignant.getId() : null;
    }


    public void setClasseId(Long classeId) {
        if (this.classe == null) {
            this.classe = new ClasseDTO();
        }
        this.classe.setId(classeId);
    }

    public Long getClasseId() {
        return this.classe != null ? this.classe.getId() : null;
    }

    public void setMatiereId(Long matiereId) {
        if (this.matiere == null) {
            this.matiere = new MatiereDTO();
        }
        this.matiere.setId(matiereId);
    }

    public Long getMatiereId() {
        return this.matiere != null ? this.matiere.getId() : null;
    }

}