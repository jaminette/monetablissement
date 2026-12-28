package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "evaluations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Evaluation extends RattacheEtablissement {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String typeNote; // "Note 1", "Note 2", "Contrôle", etc. (défini par le prof)
    
    @Column(nullable = false)
    private LocalDate dateEvaluation;
    
    @Column(nullable = false)
    private Integer dureeMinutes;
    
    @Column
    private String description; // Optionnel: chapitre, consignes, etc.
    
    @Column(nullable = false)
    private LocalDateTime dateAnnonce; // Quand l'évaluation a été annoncée
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private StatutEvaluation statut = StatutEvaluation.ANNONCEE;
    
    @Column(nullable = false)
    @Builder.Default
    private Boolean visible = true; // Pour affichage dans l'emploi du temps élève
    
    // Relations
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;
    
    @ManyToOne(fetch = FetchType.LAZY)  
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "matiere_id", nullable = false) 
    private Matiere matiere;
    
    // Méthode utilitaire pour vérifier si l'évaluation est passée
    public boolean isPassee() {
        return LocalDate.now().isAfter(this.dateEvaluation);
    }
    
    // Méthode utilitaire pour vérifier si l'évaluation doit être masquée
    public boolean doitEtreMasquee() {
        return isPassee() && !this.visible;
    }
    
    public enum StatutEvaluation {
        ANNONCEE("Annoncée"),
        EN_COURS_SAISIE("En cours de saisie"),
        TERMINEE("Terminée");
        
        private final String libelle;
        
        StatutEvaluation(String libelle) {
            this.libelle = libelle;
        }
        
        public String getLibelle() {
            return libelle;
        }
    }
}