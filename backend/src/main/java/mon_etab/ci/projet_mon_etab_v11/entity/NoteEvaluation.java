package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "notes_evaluations", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"evaluation_id", "eleve_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NoteEvaluation extends RattacheEtablissement {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(precision = 4, scale = 2) // Ex: 19.75
    private BigDecimal noteObtenue;
    
    @Column(precision = 4, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal noteMax = BigDecimal.valueOf(20); // Par défaut sur 20
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private StatutNote statut = StatutNote.NON_SAISIE;
    
    @Column(length = 500)
    private String appreciation; // Génération automatique basée sur la note
    
    @Column
    private LocalDateTime dateSaisie;
    
    // Relations
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evaluation_id", nullable = false)
    private Evaluation evaluation;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant; // Qui a saisi la note
    
    // Méthodes utilitaires
    public boolean isAbsent() {
        return this.statut == StatutNote.ABSENT;
    }
    
    public boolean isNotee() {
        return this.statut == StatutNote.NOTEE && this.noteObtenue != null;
    }
    
    public double getPourcentage() {
        if (noteObtenue == null || noteMax == null || noteMax.compareTo(BigDecimal.ZERO) == 0) {
            return 0.0;
        }
        return (noteObtenue.doubleValue() / noteMax.doubleValue()) * 100;
    }
    
    // Génération automatique de l'appréciation basée sur le pourcentage
    public void genererAppreciation() {
        if (this.statut == StatutNote.ABSENT) {
            this.appreciation = "Élève absent";
            return;
        }
        
        if (noteObtenue == null) {
            this.appreciation = "Note non saisie";
            return;
        }
        
        double pourcentage = getPourcentage();
        
        if (pourcentage >= 90) {
            this.appreciation = "Excellent travail";
        } else if (pourcentage >= 80) {
            this.appreciation = "Très bien";
        } else if (pourcentage >= 70) {
            this.appreciation = "Bien";
        } else if (pourcentage >= 60) {
            this.appreciation = "Assez bien";
        } else if (pourcentage >= 50) {
            this.appreciation = "Passable";
        } else if (pourcentage >= 40) {
            this.appreciation = "Insuffisant";
        } else {
            this.appreciation = "Très insuffisant";
        }
    }
    
    public enum StatutNote {
        NON_SAISIE("Non saisie"),
        ABSENT("Absent"),
        NOTEE("Notée");
        
        private final String libelle;
        
        StatutNote(String libelle) {
            this.libelle = libelle;
        }
        
        public String getLibelle() {
            return libelle;
        }
    }
}