package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification;

import java.time.LocalDateTime;

/** Notification adressée à un utilisateur (centre de notifications, éventuellement e-mail / SMS). */
@Entity
@Table(name = "notifications", indexes = @Index(columnList = "destinataire_id, lue"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "destinataire_id")
    private Utilisateur destinataire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeNotification type;

    @Column(nullable = false, length = 140)
    private String titre;

    @Column(length = 600)
    private String texte;

    /** Page à ouvrir (chemin interne, ex. /parent/scolarite). */
    @Column(length = 200)
    private String lien;

    private boolean lue;

    @Column(nullable = false)
    private LocalDateTime creeLe;
}
