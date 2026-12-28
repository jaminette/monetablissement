package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@org.hibernate.annotations.Filter(name = Utilisateur.FILTRE, condition = Utilisateur.CONDITION, deduceAliasInjectionPoints = false,
        aliases = @org.hibernate.annotations.SqlFragmentAlias(alias = "t", table = "eleve"))
public class Eleve extends Utilisateur {

    @ManyToOne
    private Classe classe;

    @ManyToOne
    @JoinColumn(name = "parent_id")
    private Parent parent;

    private String photoPath;

    private String matricule; // Matricule de l'élève

    @Column(nullable = false)
    private String nationalite;

    // Plus d'unicité globale : deux établissements peuvent utiliser le même code
    private String eleveCode; // Format: STU2024001

    @OneToMany(mappedBy = "eleve")
    private List<Note> notes = new ArrayList<>();

    @OneToMany(mappedBy = "eleve")
    private List<Absence> absences = new ArrayList<>();

    // Identifiants bancaires de l'élève (persistés localement)
    @Column(name = "bank_account_id")
    private String bankAccountId;

    @Column(name = "bank_account_number")
    private String bankAccountNumber;

    @Column(name = "bank_student_external_id")
    private String bankStudentExternalId;
}
