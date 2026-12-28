package mon_etab.ci.projet_mon_etab_v11.config.etablissement;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.config.Chiffrement;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Au démarrage (schéma déjà à jour) : colonnes des clés PayDunya élargies pour le texte chiffré (PostgreSQL ne les
 * agrandit pas tout seul), puis chiffrement des clés encore enregistrées en clair.
 */
@Slf4j
@Component
public class MigrationSecrets {

    private static final String[] COLONNES = {"master_key", "private_key", "token"};

    private final JdbcTemplate jdbc;
    private final Chiffrement chiffrement;

    public MigrationSecrets(EntityManagerFactory schemaDejaAJour, JdbcTemplate jdbc, Chiffrement chiffrement) {
        this.jdbc = jdbc;
        this.chiffrement = chiffrement;
    }

    @PostConstruct
    public void migrer() {
        String base = jdbc.execute((java.sql.Connection c) -> c.getMetaData().getDatabaseProductName());
        if (base != null && base.toLowerCase().contains("postgres")) {
            for (String c : COLONNES) {
                jdbc.execute("alter table comptes_paydunya alter column " + c + " type varchar(400)");
            }
        }
        int n = 0;
        for (Map<String, Object> l : jdbc.queryForList("select etablissement_id, master_key, private_key, token from comptes_paydunya")) {
            boolean clair = false;
            String[] v = new String[3];
            for (int i = 0; i < 3; i++) {
                v[i] = (String) l.get(COLONNES[i]);
                if (v[i] != null && !Chiffrement.chiffre(v[i])) {
                    v[i] = chiffrement.chiffrer(v[i]);
                    clair = true;
                }
            }
            if (clair) {
                jdbc.update("update comptes_paydunya set master_key = ?, private_key = ?, token = ? where etablissement_id = ?",
                        v[0], v[1], v[2], l.get("etablissement_id"));
                n++;
            }
        }
        if (n > 0) {
            log.info("Clés PayDunya chiffrées : {} établissement(s)", n);
        }
    }
}
