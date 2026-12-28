package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutAnnee;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Année scolaire (ex. 2026-2027) et ses périodes d'évaluation. */
@Entity
@Table(name = "annees_scolaires", uniqueConstraints = @UniqueConstraint(columnNames = {"etablissement_id", "libelle"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnneeScolaire extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique dans chaque établissement (deux écoles ont chacune leur « 2026-2027 »). */
    @Column(nullable = false, length = 20)
    private String libelle;

    @Column(nullable = false)
    private LocalDate dateDebut;

    @Column(nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutAnnee statut;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DecoupageAnnee decoupage;

    @OneToMany(mappedBy = "annee", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("ordre ASC")
    @Builder.Default
    private List<PeriodeScolaire> periodes = new ArrayList<>();

    private OffsetDateTime clotureeLe;
}
