package mon_etab.ci.projet_mon_etab_v11.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.entity.NoteEvaluation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NoteEvaluationDTO {
    
    private Long id;
    
    private BigDecimal noteObtenue;
    
    private BigDecimal noteMax;
    
    private NoteEvaluation.StatutNote statut;
    
    private String appreciation;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dateSaisie;
    
    // Relations
    private EvaluationDTO evaluation;
    private EleveDTO eleve;
    private EnseignantDTO enseignant;
    
    // Données calculées
    private double pourcentage;
    
    // Constructeur pour la saisie rapide (utilisé dans les formulaires)
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SaisieRapideDTO {
        private Long eleveId;
        private String eleveNom;
        private String elevePrenom;
        private BigDecimal noteObtenue;
        private NoteEvaluation.StatutNote statut;
        private String appreciation;
        
        // Pour l'affichage dans les formulaires de saisie
        public String getEleveNomComplet() {
            return elevePrenom + " " + eleveNom;
        }
        
        public boolean isAbsent() {
            return statut == NoteEvaluation.StatutNote.ABSENT;
        }
        
        public boolean isNotee() {
            return statut == NoteEvaluation.StatutNote.NOTEE && noteObtenue != null;
        }
    }
    
    // Méthodes utilitaires
    public String getStatutAffichage() {
        if (statut != null) {
            return statut.getLibelle();
        }
        return "Non défini";
    }
    
    public String getNoteAffichage() {
        if (statut == NoteEvaluation.StatutNote.ABSENT) {
            return "Absent";
        }
        if (noteObtenue != null && noteMax != null) {
            return noteObtenue + "/" + noteMax;
        }
        return "Non saisie";
    }
    
    public boolean isAbsent() {
        return statut == NoteEvaluation.StatutNote.ABSENT;
    }
    
    public boolean isNotee() {
        return statut == NoteEvaluation.StatutNote.NOTEE && noteObtenue != null;
    }
}