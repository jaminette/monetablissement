package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.stereotype.Component;

/** Connexions réussies, échouées et déconnexions dans le journal des actions. */
@Component
@RequiredArgsConstructor
public class JournalConnexions {

    private final JournalService journal;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant etablissements;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement execution;

    /** Noté dans l'établissement du compte (un e-mail inconnu : au journal de la plateforme). */
    private void noter(String compte, String action, String detail) {
        Long etab = etablissements.deCompte(compte);
        Long cible = mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.reel(etab) ? etab
                : mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.RACINE;
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            journal.noterPour(compte, DomaineJournal.CONNEXION, action, detail);
        } else {
            execution.executer(cible, () -> journal.noterPour(compte, DomaineJournal.CONNEXION, action, detail));
        }
    }

    @EventListener
    public void reussie(InteractiveAuthenticationSuccessEvent e) {
        noter(e.getAuthentication().getName(), "Connexion", null);
    }

    @EventListener
    public void echec(AbstractAuthenticationFailureEvent e) {
        Object nom = e.getAuthentication().getPrincipal();
        noter(nom == null ? "inconnu" : nom.toString(), "Échec de connexion",
                e.getException().getClass().getSimpleName().replace("Exception", ""));
    }

    @EventListener
    public void deconnexion(LogoutSuccessEvent e) {
        noter(e.getAuthentication().getName(), "Déconnexion", null);
    }
}
