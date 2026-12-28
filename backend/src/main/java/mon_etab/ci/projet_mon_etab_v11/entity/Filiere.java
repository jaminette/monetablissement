package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/** Filière (ou série) proposée par l'établissement : Informatique, Gestion, Série D… */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Filiere extends RattacheEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    /** Sigle court : INFO, GEST, MIAGE… */
    private String code;

    /** Faculté, UFR ou département de rattachement. */
    private String departement;

    /** Licence, Master, BTS, Série… */
    private String cycle;

    /** Durée de la formation en années. */
    private Integer dureeAnnees;

    @Column(length = 1000)
    private String description;

    @Builder.Default
    @OneToMany(mappedBy = "filiere")
    private List<Classe> classes = new ArrayList<>();
}
