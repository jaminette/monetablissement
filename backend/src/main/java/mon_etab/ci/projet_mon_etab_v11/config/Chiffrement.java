package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Chiffrement des secrets stockés en base (clés PayDunya des établissements) : AES-256-GCM.
 * <p>
 * La clé vient de {@code app.chiffrement.cle} (variable CHIFFREMENT_CLE, au moins 32 caractères), sinon elle est
 * dérivée du secret JWT. Attention : changer cette clé (ou le secret JWT sans CHIFFREMENT_CLE) rend illisibles les
 * secrets déjà enregistrés ; il faut alors les saisir de nouveau.
 * Format stocké : {@code v1:} suivi du base64 de (IV 12 octets + texte chiffré et étiquette).
 */
@Slf4j
@Component
public class Chiffrement {

    private static final String PREFIXE = "v1:";
    private static final SecureRandom ALEA = new SecureRandom();

    private final SecretKeySpec cle;

    public Chiffrement(@Value("${app.chiffrement.cle:}") String dediee,
                       @Value("${security.authentication.jwt.base64-secret:}") String jwt) {
        String source;
        if (StringUtils.hasText(dediee)) {
            if (dediee.trim().length() < 32) {
                throw new IllegalStateException("CHIFFREMENT_CLE doit compter au moins 32 caractères.");
            }
            source = "dediee:" + dediee.trim();
        } else {
            log.warn("CHIFFREMENT_CLE absente : la clé de chiffrement des secrets est dérivée du secret JWT. "
                    + "Définissez CHIFFREMENT_CLE pour pouvoir changer le secret JWT sans perdre les clés PayDunya.");
            source = "jwt:" + (jwt == null ? "" : jwt.trim());
        }
        try {
            byte[] k = MessageDigest.getInstance("SHA-256").digest(("smart-academy/secrets/" + source).getBytes(StandardCharsets.UTF_8));
            this.cle = new SecretKeySpec(k, "AES");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean chiffre(String valeur) {
        return valeur != null && valeur.startsWith(PREFIXE);
    }

    public String chiffrer(String clair) {
        if (clair == null) {
            return null;
        }
        try {
            byte[] iv = new byte[12];
            ALEA.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, cle, new GCMParameterSpec(128, iv));
            byte[] chiffre = c.doFinal(clair.getBytes(StandardCharsets.UTF_8));
            return PREFIXE + Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + chiffre.length).put(iv).put(chiffre).array());
        } catch (Exception e) {
            throw new IllegalStateException("Chiffrement impossible", e);
        }
    }

    /** Texte clair ; une ancienne valeur non chiffrée est rendue telle quelle. Lève une exception si la clé a changé. */
    public String dechiffrer(String valeur) {
        if (valeur == null || !chiffre(valeur)) {
            return valeur;
        }
        try {
            byte[] tout = Base64.getDecoder().decode(valeur.substring(PREFIXE.length()));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, cle, new GCMParameterSpec(128, tout, 0, 12));
            return new String(c.doFinal(tout, 12, tout.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Secret illisible : la clé de chiffrement a changé", e);
        }
    }
}
