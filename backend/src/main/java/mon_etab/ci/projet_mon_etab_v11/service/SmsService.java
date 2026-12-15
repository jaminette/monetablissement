package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Envoi de SMS par une passerelle HTTP (agrégateur local : Orange, MTN, Moov…).
 * Configuration : {@code app.sms.url} (POST JSON {to, from, message}), {@code app.sms.token} (Bearer),
 * {@code app.sms.expediteur}. Sans URL, les SMS sont seulement écrits dans le journal.
 */
@Service
@Slf4j
public class SmsService {

    private final String url;
    private final String token;
    private final String expediteur;
    private final String indicatif;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public SmsService(@Value("${app.sms.url:}") String url, @Value("${app.sms.token:}") String token,
                      @Value("${app.sms.expediteur:SmartAcad}") String expediteur, @Value("${app.sms.indicatif:225}") String indicatif) {
        this.url = url;
        this.token = token;
        this.expediteur = expediteur;
        this.indicatif = indicatif;
    }

    public boolean disponible() {
        return url != null && !url.isBlank();
    }

    /** Numéro au format international (+225…) ; null s'il est inexploitable. */
    String normaliser(String numero) {
        if (numero == null) {
            return null;
        }
        String n = numero.replaceAll("[^0-9+]", "");
        if (n.startsWith("00")) {
            n = "+" + n.substring(2);
        }
        if (!n.startsWith("+")) {
            n = "+" + indicatif + n;
        }
        return n.length() >= 11 ? n : null;
    }

    /** Envoie un SMS ; renvoie false si non envoyé (pas de passerelle, numéro invalide, erreur). */
    public boolean envoyer(String numero, String message) {
        String to = normaliser(numero);
        if (to == null) {
            return false;
        }
        String texte = message.length() > 300 ? message.substring(0, 297) + "..." : message;
        if (!disponible()) {
            log.info("SMS (passerelle non configurée) vers {} : {}", to, texte);
            return false;
        }
        try {
            String json = "{\"to\":\"" + echapper(to) + "\",\"from\":\"" + echapper(expediteur) + "\",\"message\":\"" + echapper(texte) + "\"}";
            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
            if (token != null && !token.isBlank()) {
                req.header("Authorization", "Bearer " + token);
            }
            int code = client.send(req.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
            if (code / 100 != 2) {
                log.warn("SMS refusé par la passerelle ({}) pour {}", code, to);
                return false;
            }
            return true;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("SMS non envoyé à {} : {}", to, e.getMessage());
            return false;
        }
    }

    private static String echapper(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> { }
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.toString();
    }
}
