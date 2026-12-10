package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Relance;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.RelanceRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Relances des familles en retard de paiement : e-mail (si configuré) et avis imprimable, avec historique. */
@Service
@Slf4j
@RequiredArgsConstructor
public class RelanceService {

    private final ScolariteService scolariteService;
    private final RelanceRepository relanceRepository;
    private final EleveRepository eleveRepository;
    private final ObjectProvider<JavaMailSender> mail;
    private final Montants montants;
    private final ParametresService parametres;
    private final NotificationService notifications;

    public record Resultat(int emails, int sansEmail, List<ScolariteService.Situation> aImprimer) {}

    public boolean emailDisponible() {
        return mail.getIfAvailable() != null;
    }

    /** Situations en retard parmi les élèves donnés (ou de tous les inscrits si la liste est vide). */
    @Transactional(readOnly = true)
    public List<ScolariteService.Situation> enRetard(Collection<Long> eleveIds) {
        List<ScolariteService.Situation> sits = eleveIds == null || eleveIds.isEmpty()
                ? scolariteService.situationsInscrits(null)
                : scolariteService.situations(eleveRepository.findAllById(eleveIds));
        return sits.stream().filter(s -> s.enRetard() > 0).toList();
    }

    /** Nom du parent (ou « Madame, Monsieur ») pour chaque élève. */
    @Transactional(readOnly = true)
    public Map<Long, String> responsables(Collection<Long> eleveIds) {
        Map<Long, String> r = new HashMap<>();
        eleveRepository.findAllById(eleveIds).forEach(e -> {
            if (e.getParent() != null) {
                r.put(e.getId(), (e.getParent().getPrenom() + " " + e.getParent().getNom()).trim());
            }
        });
        return r;
    }

    /** Envoie un e-mail aux parents joignables et trace chaque relance ; les autres sont à imprimer. */
    @Transactional
    public Resultat relancer(Collection<Long> eleveIds, String par) {
        JavaMailSender envoi = mail.getIfAvailable();
        int emails = 0;
        List<ScolariteService.Situation> aImprimer = new ArrayList<>();
        for (var s : enRetard(eleveIds)) {
            Eleve e = eleveRepository.findById(s.eleveId()).orElseThrow();
            String adresse = e.getParent() != null ? e.getParent().getEmail() : null;
            boolean envoye = false;
            if (envoi != null && adresse != null && adresse.contains("@")) {
                try {
                    SimpleMailMessage m = new SimpleMailMessage();
                    m.setTo(adresse);
                    m.setSubject("Rappel : frais de scolarité de " + e.getPrenom());
                    m.setText("Madame, Monsieur,\n\nSauf erreur de notre part, les frais de scolarité de " + e.getPrenom() + " " + e.getNom()
                            + (s.classe() != null ? " (" + s.classe() + ")" : "") + " présentent un montant échu non réglé de "
                            + montants.f(s.enRetard()) + ".\n\nMerci de régulariser ce montant auprès de l'établissement ou depuis votre espace parent. "
                            + "Si le paiement a déjà été effectué, merci de ne pas tenir compte de ce message.\n\n"
                            + parametres.nomEtablissement());
                    envoi.send(m);
                    envoye = true;
                    emails++;
                } catch (RuntimeException ex) {
                    log.warn("Relance non envoyée à {} : {}", adresse, ex.getMessage());
                }
            }
            if (!envoye) {
                aImprimer.add(s);
            }
            if (e.getParent() != null) {
                notifications.notifier(e.getParent(), mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification.RELANCE,
                        "Frais de scolarité : " + montants.f(s.enRetard()) + " en retard",
                        "Les frais de " + e.getPrenom() + " présentent un montant échu non réglé. Merci de régulariser.", "/parent/scolarite", false);
            }
            relanceRepository.save(Relance.builder().eleve(e).montantEnRetard(s.enRetard()).date(LocalDateTime.now())
                    .canal(envoye ? "e-mail" : "avis à imprimer").par(par).build());
        }
        return new Resultat(emails, aImprimer.size(), aImprimer);
    }

    @Transactional(readOnly = true)
    public List<Relance> historique(Long eleveId) {
        return relanceRepository.findByEleveIdOrderByDateDesc(eleveId);
    }
}
