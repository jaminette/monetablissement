package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "school_bank_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SchoolBankConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Code de la banque choisie (ex: "BANK_XYZ")
    @Column(length = 100)
    private String selectedBankCode;

    // Compte bancaire de l'établissement retourné par l'API externe
    @Column(length = 150)
    private String schoolAccountId;

    // Clé API à utiliser pour cette banque (si spécifique)
    @Column(length = 255)
    private String apiKey;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        createdAt = OffsetDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}
