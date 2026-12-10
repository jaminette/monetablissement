package mon_etab.ci.projet_mon_etab_v11.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.JournalAction;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.JournalActionRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Journal des actions. L'auteur est la personne connectée (sinon « système »), l'adresse IP celle de la requête.
 * Une écriture dans le journal ne doit jamais faire échouer l'action journalisée.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JournalService {

    private final JournalActionRepository repository;
    private final UtilisateurRepository utilisateurRepository;

    /** Note une action de la personne connectée (dans la transaction de l'action : annulée avec elle). */
    @Transactional
    public void noter(DomaineJournal domaine, String action, String detail) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String auteur = auth == null || auth instanceof AnonymousAuthenticationToken ? null : auth.getName();
        ecrire(auteur, domaine, action, detail);
    }

    /** Note une action d'un auteur connu (connexion, mot de passe oublié…), dans sa propre transaction. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void noterPour(String auteur, DomaineJournal domaine, String action, String detail) {
        ecrire(auteur, domaine, action, detail);
    }

    private void ecrire(String auteur, DomaineJournal domaine, String action, String detail) {
        try {
            var u = auteur == null ? null : utilisateurRepository.findByEmail(auteur).orElse(null);
            repository.save(JournalAction.builder().quand(LocalDateTime.now())
                    .auteur(auteur == null ? "système" : couper(auteur.toLowerCase(Locale.ROOT), 160))
                    .nomAuteur(u == null ? null : couper(u.getPrenom() + " " + u.getNom(), 160))
                    .role(u == null || u.getRole() == null ? null : u.getRole().name())
                    .domaine(domaine).action(couper(action, 120)).detail(couper(detail, 600)).ip(ip()).build());
        } catch (RuntimeException e) {
            log.warn("Journal non écrit ({} {}) : {}", domaine, action, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<JournalAction> rechercher(LocalDate du, LocalDate au, DomaineJournal domaine, String texte) {
        String t = texte == null ? "" : texte.trim().toLowerCase(Locale.ROOT);
        return repository.findByQuandBetweenOrderByQuandDescIdDesc(du.atStartOfDay(), au.plusDays(1).atStartOfDay()).stream()
                .filter(j -> domaine == null || j.getDomaine() == domaine)
                .filter(j -> t.isEmpty() || contient(j.getAuteur(), t) || contient(j.getNomAuteur(), t) || contient(j.getAction(), t)
                        || contient(j.getDetail(), t) || contient(j.getIp(), t))
                .toList();
    }

    /** Échecs de connexion récents d'un identifiant (alerte de la page journal). */
    @Transactional(readOnly = true)
    public long echecsRecents(String email, int heures) {
        return repository.countByAuteurAndActionAndQuandAfter(email.toLowerCase(Locale.ROOT), "Échec de connexion", LocalDateTime.now().minusHours(heures));
    }

    private static boolean contient(String s, String t) {
        return s != null && s.toLowerCase(Locale.ROOT).contains(t);
    }

    private static String couper(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    static String ip() {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a) {
                HttpServletRequest r = a.getRequest();
                String f = r.getHeader("X-Forwarded-For");
                return couper(f != null && !f.isBlank() ? f.split(",")[0].trim() : r.getRemoteAddr(), 64);
            }
        } catch (RuntimeException ignore) {
            // hors requête
        }
        return null;
    }
}
