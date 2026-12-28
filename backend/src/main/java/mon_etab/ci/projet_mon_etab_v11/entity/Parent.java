package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@org.hibernate.annotations.Filter(name = Utilisateur.FILTRE, condition = Utilisateur.CONDITION, deduceAliasInjectionPoints = false,
        aliases = @org.hibernate.annotations.SqlFragmentAlias(alias = "t", table = "parent"))
public class Parent extends Utilisateur{
    @OneToMany(mappedBy = "parent", cascade = CascadeType.ALL)
    @Builder.Default
    private List<Eleve> enfants = new ArrayList<>();

    // Nouveaux champs pour la banque
    private String typeDocumentIdentite; // CNI, Passeport, etc.
    private String numeroDocumentIdentite;

    // Champs pour le compte bancaire
    private String compteBancaireId; // ID du compte créé chez la banque
    private Boolean compteBancaireActif;
    private LocalDate dateCreationCompteBancaire;
    // Numéro de compte (API publique renvoie souvent ce champ)
    private String compteBancaireNumero;

}
