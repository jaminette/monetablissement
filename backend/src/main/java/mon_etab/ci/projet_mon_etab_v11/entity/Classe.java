package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Classe extends RattacheEtablissement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nom;

    /** Filière de rattachement (obligatoire dans le supérieur). */
    @ManyToOne
    @JoinColumn(name = "filiere_id")
    private Filiere filiere;

    /** Niveau dans la filière : L1, L2, M1, BTS 1… */
    private String niveau;

    @OneToMany(mappedBy = "classe")
    private List<Eleve> eleves = new ArrayList<>();

    @OneToMany(mappedBy = "classe")
    private List<Cours> cours = new ArrayList<>();
}
