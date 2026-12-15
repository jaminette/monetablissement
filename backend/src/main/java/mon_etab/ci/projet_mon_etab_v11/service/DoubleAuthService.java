package mon_etab.ci.projet_mon_etab_v11.service;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Double authentification par code à 6 chiffres (e-mail, et SMS si configuré et numéro connu).
 * Le code n'est gardé que dans la session, sous forme d'empreinte, 10 minutes et 5 essais au plus.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DoubleAuthService {

    /** Connexion en attente du code. */
    public static final String CONNEXION = "DOUBLE_AUTH_CONNEXION";
    /** Activation en cours depuis le profil. */
    public static final String ACTIVATION = "DOUBLE_AUTH_ACTIVATION";
    public static final int ESSAIS = 5;
    static final Duration VALIDITE = Duration.ofMinutes(10);
    static final Duration ATTENTE_RENVOI = Duration.ofSeconds(60);
    private static final SecureRandom HASARD = new SecureRandom();

    private final EnvoiMail mail;
    private final SmsService sms;

    public enum Resultat { OK, FAUX, EXPIRE }

    /** Code en attente (en session). */
    public static final class Code implements Serializable {
        final byte[] empreinte;
        final LocalDateTime expire;
        final LocalDateTime envoye;
        int essais;
        final String destination;

        Code(byte[] empreinte, String destination) {
            this.empreinte = empreinte;
            this.envoye = LocalDateTime.now();
            this.expire = envoye.plus(VALIDITE);
            this.destination = destination;
        }

        public int getEssaisRestants() {
            return Math.max(0, ESSAIS - essais);
        }

        public String getDestination() {
            return destination;
        }
    }

    /** Concerne la direction et le personnel administratif. */
    public static boolean concerne(Utilisateur u) {
        return u != null && (u.getRole() == UserRole.ADMIN || u.getRole() == UserRole.STAFF);
    }

    public boolean emailDisponible() {
        return mail.disponible();
    }

    /** Crée et envoie un code ; il remplace le précédent de la même clé. */
    public Code envoyer(Utilisateur u, HttpSession session, String cle) {
        String code = String.format("%06d", HASARD.nextInt(1_000_000));
        String texte = "Votre code de vérification Smart Academy : " + code + "\nIl est valable 10 minutes. Ne le communiquez à personne.";
        boolean parMail = mail.envoyer(u.getEmail(), "Smart Academy : code de vérification " + code, texte);
        boolean parSms = u.getTelephone() != null && !u.getTelephone().isBlank() && sms.disponible() && sms.envoyer(u.getTelephone(), texte);
        if (!parMail && !parSms) {
            // Aucun canal configuré (développement) : le code n'est visible que dans le journal du serveur
            log.warn("Aucun e-mail ni SMS configuré. Code de vérification pour {} : {}", u.getEmail(), code);
        }
        String destination = masquer(u.getEmail()) + (parSms ? " et par SMS" : "");
        Code c = new Code(empreinte(code), destination);
        session.setAttribute(cle, c);
        return c;
    }

    /** Peut-on renvoyer un code (une minute après le précédent) ? */
    public boolean renvoiPossible(HttpSession session, String cle) {
        Code c = (Code) session.getAttribute(cle);
        return c == null || LocalDateTime.now().isAfter(c.envoye.plus(ATTENTE_RENVOI));
    }

    public Resultat verifier(HttpSession session, String cle, String saisie) {
        Code c = session == null ? null : (Code) session.getAttribute(cle);
        if (c == null || LocalDateTime.now().isAfter(c.expire) || c.essais >= ESSAIS) {
            return Resultat.EXPIRE;
        }
        String propre = saisie == null ? "" : saisie.replaceAll("\\s", "");
        if (MessageDigest.isEqual(c.empreinte, empreinte(propre))) {
            session.removeAttribute(cle);
            return Resultat.OK;
        }
        c.essais++;
        session.setAttribute(cle, c);
        return c.essais >= ESSAIS ? Resultat.EXPIRE : Resultat.FAUX;
    }

    static String masquer(String email) {
        if (email == null || !email.contains("@")) return "votre adresse";
        String[] p = email.split("@", 2);
        String debut = p[0].length() <= 2 ? p[0].substring(0, 1) : p[0].substring(0, 2);
        return debut + "•••@" + p[1];
    }

    private static byte[] empreinte(String code) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(("monetab-2fa:" + code).getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
