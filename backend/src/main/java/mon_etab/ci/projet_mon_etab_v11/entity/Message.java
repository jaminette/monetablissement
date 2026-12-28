package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Message extends RattacheEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "expediteur_id")
    private Utilisateur expediteur;

    @ManyToOne
    @JoinColumn(name = "destinataire_id")
    private Utilisateur destinataire;

    private String contenu;

    private LocalDateTime dateEnvoi;

    // === NOUVEAUX CHAMPS POUR LE FORUM ===
    
    @Column(name = "titre")
    private String titre; // Pour les sujets de forum
    
    @Column(name = "categorie_forum")
    private String categorieForum; // Catégorie du forum (ex: "Général", "Académique", "Événements")
    
    @Column(name = "type_message")
    @Enumerated(EnumType.STRING)
    private TypeMessage typeMessage = TypeMessage.MESSAGE_PRIVE; // SUJET_FORUM, COMMENTAIRE_FORUM, MESSAGE_PRIVE
    
    @ManyToOne
    @JoinColumn(name = "message_parent_id")
    private Message messageParent; // Pour les réponses/commentaires
    
    @OneToMany(mappedBy = "messageParent", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Message> reponses; // Commentaires/réponses
    
    @Column(name = "est_epingle")
    private Boolean estEpingle = false; // Pour épingler des sujets importants
    
    @Column(name = "est_ferme")
    private Boolean estFerme = false; // Pour fermer un sujet aux nouveaux commentaires

    @PrePersist
    protected void onCreate() {
        if (dateEnvoi == null) {
            dateEnvoi = LocalDateTime.now();
        }
    }

    // Enum pour les types de messages
    public enum TypeMessage {
        MESSAGE_PRIVE,
        SUJET_FORUM,
        COMMENTAIRE_FORUM
    }
}
