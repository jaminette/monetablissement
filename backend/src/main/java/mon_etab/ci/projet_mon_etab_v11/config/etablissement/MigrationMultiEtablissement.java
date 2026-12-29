package mon_etab.ci.projet_mon_etab_v11.config.etablissement;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.config.ContraintesEnumPostgres;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Passage au multi-établissements, rejoué sans risque à chaque démarrage, avant les autres initialisations :
 * <ol>
 *   <li>crée l'établissement n° 1 s'il n'existe aucun établissement ;</li>
 *   <li>rattache à l'établissement n° 1 toutes les lignes qui n'ont pas encore d'établissement ;</li>
 *   <li>PostgreSQL : retire les unicités devenues propres à chaque établissement (libellé d'année, code élève)
 *       et garantit qu'une adresse e-mail ne sert qu'à un seul compte sur toute la plateforme.</li>
 * </ol>
 * Flyway a déjà créé ou mis à niveau le schéma (colonne {@code etablissement_id} comprise) quand ce code s'exécute.
 */
@Component
@Slf4j
public class MigrationMultiEtablissement {

    private final JdbcTemplate jdbc;
    private final ContraintesEnumPostgres contraintesEnum;

    public MigrationMultiEtablissement(EntityManagerFactory schemaDejaAJour, JdbcTemplate jdbc, ContraintesEnumPostgres contraintesEnum) {
        this.jdbc = jdbc;
        this.contraintesEnum = contraintesEnum;
    }

    @PostConstruct
    public void migrer() {
        boolean postgres = postgres();
        if (postgres) {
            // Les comptes SUPER_ADMIN créés juste après doivent passer la contrainte du rôle
            contraintesEnum.mettreAJour();
        }
        creerEtablissementHistorique(postgres);
        rattacherLignesOrphelines();
        if (postgres) {
            retirerUnicite("annees_scolaires", "libelle");
            retirerUnicite("eleve", "eleve_code");
            emailUnique();
        }
    }

    private boolean postgres() {
        String base = jdbc.execute((java.sql.Connection c) -> c.getMetaData().getDatabaseProductName());
        return base != null && base.toLowerCase().contains("postgres");
    }

    private void creerEtablissementHistorique(boolean postgres) {
        Integer nombre = jdbc.queryForObject("select count(*) from etablissements", Integer.class);
        if (nombre != null && nombre > 0) {
            return;
        }
        String nom = "Mon établissement";
        try {
            List<String> noms = jdbc.queryForList("select nom from parametres_etablissement where id = 1", String.class);
            if (!noms.isEmpty() && noms.get(0) != null && !noms.get(0).isBlank()) {
                nom = noms.get(0);
            }
        } catch (RuntimeException e) {
            log.debug("Paramètres de l'établissement illisibles : {}", e.getMessage());
        }
        jdbc.update("insert into etablissements (id, nom, code, statut, cree_le) values (?, ?, ?, 'ACTIF', ?)",
                EtablissementCourant.DEFAUT, nom, "etablissement-1", Timestamp.valueOf(LocalDateTime.now()));
        // L'identifiant 1 a été posé à la main : le compteur repart après lui
        if (postgres) {
            jdbc.execute("select setval(pg_get_serial_sequence('etablissements', 'id'), (select max(id) from etablissements))");
        } else {
            jdbc.execute("alter table etablissements alter column id restart with 2");
        }
        log.info("Établissement n° 1 créé : « {} »", nom);
    }

    private void rattacherLignesOrphelines() {
        List<String> tables = jdbc.queryForList("select table_name from information_schema.columns "
                + "where lower(column_name) = 'etablissement_id' and table_schema = current_schema()", String.class);
        for (String table : tables) {
            if (!table.matches("[A-Za-z0-9_]+") || table.equalsIgnoreCase("etablissements")) {
                continue;
            }
            int n = jdbc.update("update " + table + " set etablissement_id = ? where etablissement_id is null", EtablissementCourant.DEFAUT);
            if (n > 0) {
                log.info("{} ligne(s) de {} rattachée(s) à l'établissement n° 1", n, table);
            }
        }
    }

    /** Retire la contrainte UNIQUE (colonne) seule, créée avant le multi-établissements. */
    private void retirerUnicite(String table, String colonne) {
        List<String> noms = jdbc.queryForList("select conname from pg_constraint where contype = 'u' "
                + "and conrelid = to_regclass(?) and pg_get_constraintdef(oid) = ?", String.class, table, "UNIQUE (" + colonne + ")");
        for (String nom : noms) {
            jdbc.execute("alter table " + table + " drop constraint \"" + nom.replace("\"", "") + "\"");
            log.info("Unicité globale de {}.{} retirée (désormais propre à chaque établissement)", table, colonne);
        }
    }

    /** La connexion se fait par e-mail : un même e-mail ne peut pas servir dans deux établissements. */
    private void emailUnique() {
        try {
            jdbc.execute("create unique index if not exists ux_utilisateur_email on utilisateur (lower(email))");
        } catch (RuntimeException e) {
            log.warn("Index d'unicité des e-mails non créé (adresses en double ?) : {}", e.getMessage());
        }
    }
}
