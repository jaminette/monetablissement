package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Envoi d'un e-mail simple ; sans serveur configuré (spring.mail.host), rien n'est envoyé. */
@Slf4j
@Service
public class EnvoiMail {

    private final ObjectProvider<JavaMailSender> mail;
    private final String expediteur;
    private final boolean configure;

    public EnvoiMail(ObjectProvider<JavaMailSender> mail, @Value("${app.mail.expediteur:${spring.mail.username:}}") String expediteur,
                     @Value("${spring.mail.host:}") String serveur) {
        this.mail = mail;
        this.expediteur = expediteur;
        this.configure = serveur != null && !serveur.isBlank();
    }

    /** Vrai si un serveur d'envoi (MAIL_HOST) est renseigné. */
    public boolean disponible() {
        return configure && mail.getIfAvailable() != null;
    }

    /** Vrai si l'e-mail est parti. */
    public boolean envoyer(String a, String sujet, String texte) {
        JavaMailSender envoi = configure ? mail.getIfAvailable() : null;
        if (envoi == null || a == null || a.isBlank()) {
            return false;
        }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            if (expediteur != null && !expediteur.isBlank()) m.setFrom(expediteur);
            m.setTo(a);
            m.setSubject(sujet);
            m.setText(texte);
            envoi.send(m);
            return true;
        } catch (RuntimeException e) {
            log.warn("E-mail non envoyé à {} : {}", a, e.getMessage());
            return false;
        }
    }
}
