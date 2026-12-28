package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;

import java.time.LocalDateTime;

/** Ligne du journal : qui a fait quoi, quand et d'où. Jamais modifiée ni supprimée par l'application. */
@Entity
@Table(name = "journal_actions", indexes = {@Index(columnList = "quand"), @Index(columnList = "auteur")})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JournalAction extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime quand;

    /** E-mail de l'auteur (« système » pour les tâches automatiques). */
    @Column(length = 160)
    private String auteur;

    @Column(length = 160)
    private String nomAuteur;

    @Column(length = 20)
    private String role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DomaineJournal domaine;

    @Column(nullable = false, length = 120)
    private String action;

    @Column(length = 600)
    private String detail;

    @Column(length = 64)
    private String ip;
}
