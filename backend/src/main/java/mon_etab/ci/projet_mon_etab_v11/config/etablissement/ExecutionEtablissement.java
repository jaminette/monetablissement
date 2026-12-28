package mon_etab.ci.projet_mon_etab_v11.config.etablissement;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * Exécute un traitement au nom d'un établissement donné (ou de la plateforme, {@link EtablissementCourant#RACINE}),
 * dans une session Hibernate et une transaction neuves.
 * <p>
 * La session ouverte pour la requête (open-in-view) est mise de côté puis remise en place : Hibernate fixe
 * l'établissement à l'ouverture de la session, il en faut donc une autre. À appeler hors de toute transaction
 * (contrôleur, filtre, tâche planifiée).
 */
@Component
public class ExecutionEtablissement {

    private final EntityManagerFactory emf;
    private final PlatformTransactionManager transactions;

    public ExecutionEtablissement(EntityManagerFactory emf, PlatformTransactionManager transactions) {
        this.emf = emf;
        this.transactions = transactions;
    }

    public <T> T executer(Long etablissement, Supplier<T> traitement) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Changement d'établissement impossible au milieu d'une transaction");
        }
        Object sessionRequete = TransactionSynchronizationManager.hasResource(emf)
                ? TransactionSynchronizationManager.unbindResource(emf) : null;
        Long avant = EtablissementCourant.force();
        EtablissementCourant.forcer(etablissement);
        try {
            return new TransactionTemplate(transactions).execute(statut -> traitement.get());
        } finally {
            EtablissementCourant.forcer(avant);
            if (sessionRequete != null) {
                TransactionSynchronizationManager.bindResource(emf, sessionRequete);
            }
        }
    }

    public void executer(Long etablissement, Runnable traitement) {
        executer(etablissement, () -> {
            traitement.run();
            return null;
        });
    }

    /** Au nom de la plateforme : lit et modifie les données de tous les établissements. */
    public <T> T enPlateforme(Supplier<T> traitement) {
        return executer(EtablissementCourant.RACINE, traitement);
    }
}
