package mon_etab.ci.projet_mon_etab_v11.config;

import jakarta.persistence.EntityManagerFactory;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.metamodel.mapping.BasicValuedModelPart;
import org.hibernate.metamodel.mapping.PluralAttributeMapping;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * PostgreSQL : remet à jour les contraintes CHECK des colonnes « enum ».
 * <p>
 * Hibernate crée, avec la table, une contrainte qui n'accepte que les valeurs de l'enum connues à ce moment-là ;
 * {@code ddl-auto=update} ne la modifie jamais. Une valeur ajoutée ensuite (rôle STAFF, nouvelle fonction,
 * nouveau domaine…) est alors refusée à l'enregistrement. Au démarrage, chaque contrainte à laquelle il manque
 * une valeur est remplacée par une contrainte listant toutes les valeurs actuelles (NOT VALID : les lignes
 * existantes ne sont pas revérifiées).
 */
@Component
@Slf4j
public class ContraintesEnumPostgres {

    private final EntityManagerFactory emf;
    private final JdbcTemplate jdbc;

    public ContraintesEnumPostgres(EntityManagerFactory emf, JdbcTemplate jdbc) {
        this.emf = emf;
        this.jdbc = jdbc;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void mettreAJour() {
        try {
            String base = jdbc.execute((java.sql.Connection c) -> c.getMetaData().getDatabaseProductName());
            if (base == null || !base.toLowerCase().contains("postgres")) {
                return;
            }
            colonnesEnum().forEach(this::corriger);
        } catch (RuntimeException e) {
            log.warn("Contrôle des contraintes enum impossible : {}", e.getMessage());
        }
    }

    /** « table.colonne » → valeurs de l'enum, pour toutes les colonnes enum des entités (collections comprises). */
    private Map<String, List<String>> colonnesEnum() {
        Map<String, List<String>> colonnes = new LinkedHashMap<>();
        var sf = emf.unwrap(SessionFactoryImplementor.class);
        sf.getMappingMetamodel().forEachEntityDescriptor(entite -> entite.forEachAttributeMapping(attribut -> {
            if (attribut instanceof BasicValuedModelPart b) {
                retenir(colonnes, b);
            } else if (attribut instanceof PluralAttributeMapping p && p.getElementDescriptor() instanceof BasicValuedModelPart b) {
                retenir(colonnes, b);
            }
        }));
        return colonnes;
    }

    private static void retenir(Map<String, List<String>> colonnes, BasicValuedModelPart b) {
        Class<?> type = b.getJavaType().getJavaTypeClass();
        if (type.isEnum() && !b.isFormula()) {
            List<String> valeurs = Arrays.stream(type.getEnumConstants()).map(v -> ((Enum<?>) v).name()).toList();
            colonnes.putIfAbsent(b.getContainingTableExpression() + "." + b.getSelectionExpression(), valeurs);
        }
    }

    private void corriger(String tableColonne, List<String> valeurs) {
        int point = tableColonne.lastIndexOf('.');
        String table = tableColonne.substring(0, point);
        String colonne = tableColonne.substring(point + 1);
        if (!table.matches("[A-Za-z0-9_.]+") || !colonne.matches("[A-Za-z0-9_]+")) {
            return;
        }
        List<Map<String, Object>> contraintes = jdbc.queryForList(
                "select conname, pg_get_constraintdef(oid) as def from pg_constraint where contype = 'c' and conrelid = to_regclass(?)", table);
        for (Map<String, Object> c : contraintes) {
            String nom = (String) c.get("conname");
            String def = (String) c.get("def");
            // Contrainte « valeurs autorisées » de cette colonne (enum stocké en texte), à laquelle il manque une valeur
            if (def == null || !def.matches("(?s).*\\b" + colonne + "\\b.*") || !def.contains("'")
                    || valeurs.stream().allMatch(v -> def.contains("'" + v + "'"))) {
                continue;
            }
            String liste = valeurs.stream().map(v -> "'" + v + "'").collect(Collectors.joining(", "));
            jdbc.execute("alter table " + table + " drop constraint \"" + nom.replace("\"", "") + "\"");
            jdbc.execute("alter table " + table + " add constraint \"" + nom.replace("\"", "") + "\" check (" + colonne
                    + " is null or " + colonne + " in (" + liste + ")) not valid");
            log.info("Contrainte {} de {} mise à jour : {}", nom, tableColonne, valeurs);
        }
    }
}
