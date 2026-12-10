package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Notification;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification;
import mon_etab.ci.projet_mon_etab_v11.repository.NotificationRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Notifications : toujours dans l'application ; en plus par e-mail et/ou SMS pour les événements
 * importants, quand ces canaux sont configurés. Une notification ne fait jamais échouer l'action qui l'a déclenchée.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationService {

    /** Événements doublés d'un e-mail / d'un SMS. */
    static final Set<TypeNotification> PAR_EMAIL = EnumSet.of(TypeNotification.ABSENCE, TypeNotification.DISCIPLINE,
            TypeNotification.PAIEMENT, TypeNotification.BULLETIN);
    static final Set<TypeNotification> PAR_SMS = EnumSet.of(TypeNotification.ABSENCE, TypeNotification.DISCIPLINE);

    private final NotificationRepository repository;
    private final ObjectProvider<JavaMailSender> mail;
    private final SmsService sms;
    private final ParametresService parametres;
    private final ExecutorService envois = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "notifications");
        t.setDaemon(true);
        return t;
    });

    @Value("${app.notifications.email:true}")
    private boolean emailActif = true;

    @Value("${app.notifications.sms:true}")
    private boolean smsActif = true;

    public boolean emailDisponible() {
        return emailActif && mail.getIfAvailable() != null;
    }

    public boolean smsDisponible() {
        return smsActif && sms.disponible();
    }

    /** Notifie un utilisateur. {@code externe} : autorise l'e-mail / SMS selon le type. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifier(Utilisateur u, TypeNotification type, String titre, String texte, String lien, boolean externe) {
        if (u == null || u.getId() == null) {
            return;
        }
        try {
            repository.save(Notification.builder().destinataire(u).type(type).titre(couper(titre, 140)).texte(couper(texte, 600))
                    .lien(lien).creeLe(LocalDateTime.now()).build());
        } catch (RuntimeException e) {
            log.warn("Notification non enregistrée pour {} : {}", u.getEmail(), e.getMessage());
            return;
        }
        if (!externe) {
            return;
        }
        String email = PAR_EMAIL.contains(type) && emailDisponible() ? u.getEmail() : null;
        String tel = PAR_SMS.contains(type) && smsActif ? u.getTelephone() : null;
        if (email == null && tel == null) {
            return;
        }
        String etab = parametres.nomEtablissement();
        Runnable envoi = () -> {
            if (email != null && email.contains("@")) {
                try {
                    SimpleMailMessage m = new SimpleMailMessage();
                    m.setTo(email);
                    m.setSubject(titre);
                    m.setText((texte == null ? "" : texte) + "\n\n" + etab);
                    mail.getObject().send(m);
                } catch (RuntimeException e) {
                    log.warn("E-mail non envoyé à {} : {}", email, e.getMessage());
                }
            }
            if (tel != null) {
                sms.envoyer(tel, etab + " : " + titre + (texte != null ? ". " + texte : ""));
            }
        };
        // Envoi hors transaction et hors requête : ne ralentit pas l'utilisateur
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envois.execute(envoi);
                }
            });
        } else {
            envois.execute(envoi);
        }
    }

    /** Notifie le parent (avec e-mail / SMS) et, si demandé, l'élève (dans l'application). */
    public void notifierFamille(Eleve e, TypeNotification type, String titre, String texte, String lienParent, String lienEleve, boolean eleveAussi) {
        if (e == null) {
            return;
        }
        if (e.getParent() != null) {
            notifier(e.getParent(), type, titre, texte, lienParent, true);
        }
        if (eleveAussi) {
            notifier(e, type, titre, texte, lienEleve, false);
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> recentes(Long utilisateurId, int nombre) {
        return repository.findByDestinataireIdOrderByCreeLeDesc(utilisateurId, PageRequest.of(0, nombre));
    }

    /** Notifications des 30 derniers jours (panneau de la cloche). */
    @Transactional(readOnly = true)
    public List<Notification> trenteJours(Long utilisateurId) {
        return repository.findTop50ByDestinataireIdAndCreeLeAfterOrderByCreeLeDesc(utilisateurId, java.time.LocalDateTime.now().minusDays(30));
    }

    /** « à l'instant », « il y a 5 min », « il y a 3 h », « hier », « 12 nov. ». */
    public String quand(java.time.LocalDateTime t) {
        if (t == null) return "";
        var maintenant = java.time.LocalDateTime.now();
        long min = java.time.Duration.between(t, maintenant).toMinutes();
        if (min < 1) return "à l'instant";
        if (min < 60) return "il y a " + min + " min";
        if (t.toLocalDate().equals(maintenant.toLocalDate())) return "il y a " + (min / 60) + " h";
        if (t.toLocalDate().equals(maintenant.toLocalDate().minusDays(1))) return "hier";
        return t.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.FRENCH));
    }

    @Transactional(readOnly = true)
    public long nonLues(Long utilisateurId) {
        return repository.countByDestinataireIdAndLueFalse(utilisateurId);
    }

    /** Marque la notification lue et renvoie son lien (null si elle n'appartient pas à l'utilisateur). */
    @Transactional
    public String ouvrir(Long id, Long utilisateurId) {
        return repository.findById(id).filter(n -> n.getDestinataire().getId().equals(utilisateurId)).map(n -> {
            n.setLue(true);
            return n.getLien() != null ? n.getLien() : "/notifications";
        }).orElse(null);
    }

    @Transactional
    public void toutLire(Long utilisateurId) {
        repository.toutLire(utilisateurId);
    }

    private static String couper(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
