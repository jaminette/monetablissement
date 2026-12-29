package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.service.SauvegardeService;
import org.flywaydb.core.api.MigrationInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Migrations du schéma par Flyway (scripts de src/main/resources/db/migration), précédées d'une sauvegarde quand
 * une base qui contient déjà des données va changer. Si la sauvegarde échoue (pg_dump absent…), la migration a
 * quand même lieu : les scripts n'ajoutent que des tables, colonnes, contraintes et index.
 */
@Slf4j
@Configuration
public class MigrationsBase {

    @Bean
    public FlywayMigrationStrategy strategieMigration(SauvegardeService sauvegardes,
                                                      @Value("${app.sauvegarde.avant-migration:true}") boolean sauvegarder) {
        return flyway -> {
            MigrationInfo[] enAttente = flyway.info().pending();
            if (enAttente.length > 0) {
                log.info("Migrations du schéma à appliquer : {}", Arrays.stream(enAttente)
                        .map(m -> m.getVersion() + " (" + m.getDescription() + ")").collect(Collectors.joining(", ")));
                if (sauvegarder && baseNonVide(flyway.getConfiguration().getDataSource())) {
                    try {
                        var f = sauvegardes.sauvegarderSansJournal();
                        log.info("Sauvegarde faite avant les migrations : {} ({})", f.nom(), f.tailleLisible());
                    } catch (RuntimeException e) {
                        log.warn("Sauvegarde avant migration impossible ({}) : la migration continue.", e.getMessage());
                    }
                }
            }
            var resultat = flyway.migrate();
            if (resultat.migrationsExecuted > 0) {
                log.info("Schéma de la base en version {}", resultat.targetSchemaVersion);
            }
        };
    }

    /** La base contient-elle déjà des tables (autres que l'historique de Flyway) ? */
    private static boolean baseNonVide(javax.sql.DataSource ds) {
        try (Connection c = ds.getConnection();
             ResultSet r = c.getMetaData().getTables(c.getCatalog(), c.getSchema(), "%", new String[]{"TABLE"})) {
            while (r.next()) {
                if (!"flyway_schema_history".equalsIgnoreCase(r.getString("TABLE_NAME"))) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return true;
        }
    }
}
