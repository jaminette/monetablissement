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

    @EventListener
    public void reussie(InteractiveAuthenticationSuccessEvent e) {
        journal.noterPour(e.getAuthentication().getName(), DomaineJournal.CONNEXION, "Connexion", null);
    }

    @EventListener
    public void echec(AbstractAuthenticationFailureEvent e) {
        Object nom = e.getAuthentication().getPrincipal();
        journal.noterPour(nom == null ? "inconnu" : nom.toString(), DomaineJournal.CONNEXION, "Échec de connexion",
                e.getException().getClass().getSimpleName().replace("Exception", ""));
    }

    @EventListener
    public void deconnexion(LogoutSuccessEvent e) {
        journal.noterPour(e.getAuthentication().getName(), DomaineJournal.CONNEXION, "Déconnexion", null);
    }
}
