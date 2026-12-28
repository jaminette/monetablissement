package mon_etab.ci.projet_mon_etab_v11.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Active les tâches planifiées (@Scheduled) : sauvegarde nocturne, clôture des évaluations, facturation quotidienne.
 * {@code app.taches-planifiees=false} les coupe (tests).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.taches-planifiees", havingValue = "true", matchIfMissing = true)
public class TachesPlanifiees {
}
