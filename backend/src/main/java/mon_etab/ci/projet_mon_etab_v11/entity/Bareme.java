package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import mon_etab.ci.projet_mon_etab_v11.enums.StyleMention;
import mon_etab.ci.projet_mon_etab_v11.enums.SystemeNotation;

/**
 * Règles de notation de l'établissement (une seule ligne). Les seuils sont exprimés dans l'échelle choisie
 * (ex. 5 sur 10 au primaire, 10 sur 20 au secondaire).
 */
@Entity
@Table(name = "bareme")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Bareme extends RattacheEtablissement {
    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SystemeNotation systeme;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StyleMention styleMention;

    /** Note maximale affichée : 10, 20 ou 100. */
    private int echelle;

    /** Moyenne d'admission / de validation. */
    private double seuilAdmission;

    /** Seuils des trois mentions (tableau d'honneur / encouragements / félicitations, ou assez bien / bien / très bien). */
    private double seuilMention1;
    private double seuilMention2;
    private double seuilMention3;

    /** En dessous : avertissement travail (distinctions seulement). */
    private double seuilAvertissement;

    private boolean afficherRang;

    /** LMD : les UE d'un semestre validé se compensent entre elles. */
    private boolean compensation;

    /** LMD : une UE sous cette note ne peut pas être compensée (null : aucune). */
    private Double noteEliminatoire;
}
