package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeFrais;

import java.util.ArrayList;
import java.util.List;

/** Frais d'une année scolaire (scolarité, cantine…), pour toutes les classes ou une classe, payable en tranches. */
@Entity
@Table(name = "frais_scolaires")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Frais extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private AnneeScolaire annee;

    @Column(nullable = false, length = 80)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeFrais type;

    /** Montant total, en unités de la devise (FCFA). */
    @Column(nullable = false)
    private long montant;

    /** Classe concernée ; null = toutes les classes. */
    @ManyToOne
    private Classe classe;

    /** Obligatoire pour tous les élèves concernés ; sinon, seulement pour les élèves abonnés (cantine, transport…). */
    private boolean obligatoire;

    @OneToMany(mappedBy = "frais", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("ordre ASC")
    @Builder.Default
    private List<EcheanceFrais> echeances = new ArrayList<>();
}
