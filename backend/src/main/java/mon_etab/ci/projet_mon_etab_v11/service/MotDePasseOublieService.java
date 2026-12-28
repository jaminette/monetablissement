package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.JetonReinitialisation;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.JetonReinitialisationRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * Mot de passe oublié : lien envoyé par e-mail, valable une heure et une seule fois.
 * La réponse est la même que le compte existe ou non (on ne révèle pas les adresses inscrites).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MotDePasseOublieService {

    public static final int DUREE_MINUTES = 60;
    static final int DEMANDES_PAR_HEURE = 3;
    public static final int LONGUEUR_MIN = 8;
    private static final SecureRandom HASARD = new SecureRandom();

    private final UtilisateurRepository utilisateurRepository;
    private final JetonReinitialisationRepository jetons;
    private final PasswordEncoder passwordEncoder;
    private final EnvoiMail mail;
    private final JournalService journal;

    /** Envoie le lien si le compte existe (au plus 3 demandes par heure). Renvoie le jeton créé, ou null. */
    @Transactional
    public String demander(String email, String urlSite) {
        String mailNormalise = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        Optional<Utilisateur> compte = utilisateurRepository.findByEmail(mailNormalise);
        if (compte.isEmpty()) {
            journal.noterPour(mailNormalise, DomaineJournal.COMPTES, "Mot de passe oublié (compte inconnu)", null);
            return null;
        }
        Utilisateur u = compte.get();
        if (jetons.countByUtilisateurIdAndCreeLeAfter(u.getId(), LocalDateTime.now().minusHours(1)) >= DEMANDES_PAR_HEURE) {
            journal.noterPour(u.getEmail(), DomaineJournal.COMPTES, "Mot de passe oublié (trop de demandes)", null);
            return null;
        }
        byte[] octets = new byte[32];
        HASARD.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        jetons.save(JetonReinitialisation.builder().utilisateur(u).empreinte(empreinte(jeton))
                .creeLe(LocalDateTime.now()).expireLe(LocalDateTime.now().plusMinutes(DUREE_MINUTES)).build());
        String lien = urlSite + "/reinitialiser?jeton=" + jeton;
        boolean parti = mail.envoyer(u.getEmail(), "Smart Academy : choisir un nouveau mot de passe",
                "Bonjour " + u.getPrenom() + ",\n\nUne demande de nouveau mot de passe a été faite pour votre compte Smart Academy.\n"
                        + "Pour le choisir, ouvrez ce lien (valable " + DUREE_MINUTES + " minutes, une seule fois) :\n\n" + lien
                        + "\n\nSi vous n'êtes pas à l'origine de cette demande, ignorez ce message : votre mot de passe reste inchangé.");
        if (!parti) {
            // Pas de serveur d'e-mail : le lien n'est visible que dans le journal du serveur
            log.warn("Aucun e-mail envoyé (serveur non configuré). Lien de réinitialisation pour {} : {}", u.getEmail(), lien);
        }
        journal.noterPour(u.getEmail(), DomaineJournal.COMPTES, "Mot de passe oublié : lien envoyé", parti ? "par e-mail" : "e-mail non configuré");
        return jeton;
    }

    /** Compte concerné si le jeton est valable. */
    @Transactional(readOnly = true)
    public Optional<Utilisateur> verifier(String jeton) {
        return valide(jeton).map(JetonReinitialisation::getUtilisateur);
    }

    @Transactional
    public void reinitialiser(String jeton, String nouveau, String confirmation) {
        JetonReinitialisation j = valide(jeton).orElseThrow(() -> new IllegalStateException("Ce lien n'est plus valable : refaites une demande."));
        if (nouveau == null || nouveau.length() < LONGUEUR_MIN) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins " + LONGUEUR_MIN + " caractères.");
        }
        if (!nouveau.equals(confirmation)) {
            throw new IllegalArgumentException("La confirmation ne correspond pas au mot de passe.");
        }
        Utilisateur u = j.getUtilisateur();
        u.setMotDePasse(passwordEncoder.encode(nouveau));
        utilisateurRepository.save(u);
        // Le lien utilisé et toutes les autres demandes en cours deviennent inutilisables
        for (JetonReinitialisation autre : jetons.findByUtilisateurIdAndUtiliseLeIsNull(u.getId())) {
            autre.setUtiliseLe(LocalDateTime.now());
            jetons.save(autre);
        }
        journal.noterPour(u.getEmail(), DomaineJournal.COMPTES, "Mot de passe réinitialisé par lien", null);
    }

    private Optional<JetonReinitialisation> valide(String jeton) {
        if (jeton == null || jeton.isBlank() || jeton.length() > 100) return Optional.empty();
        return jetons.findByEmpreinte(empreinte(jeton))
                .filter(j -> j.getUtiliseLe() == null && j.getExpireLe().isAfter(LocalDateTime.now()));
    }

    public static String empreinte(String jeton) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
