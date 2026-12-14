package mon_etab.ci.projet_mon_etab_v11.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Paiement en ligne par Paystack (carte, Mobile Money, virement) : création de la page de paiement,
 * vérification d'une transaction et contrôle de la signature des notifications (webhook).
 * La clé secrète vient de PAYSTACK_SECRET_KEY ; sans elle, le paiement en ligne est indisponible.
 */
@Service
@Slf4j
public class PaystackService {

    /** Transaction vérifiée auprès de Paystack ; montant en unités (FCFA), canal tel que Paystack le donne (card, mobile_money…). */
    public record Transaction(String reference, String statut, long montant, String devise, String canal, JsonNode metadata) {
        public boolean reussie() {
            return "success".equals(statut);
        }
    }

    private final String cle;
    private final String devise;
    private final int sousUnites;
    private final RestClient client;
    private final ObjectMapper json;

    public PaystackService(@Value("${paystack.secret-key:}") String cle,
                           @Value("${paystack.base-url:https://api.paystack.co}") String url,
                           @Value("${paystack.currency:XOF}") String devise,
                           @Value("${paystack.subunits:100}") int sousUnites,
                           ObjectMapper json) {
        this.cle = cle == null ? "" : cle.trim();
        this.devise = devise;
        this.sousUnites = sousUnites;
        this.json = json;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(10));
        f.setReadTimeout(Duration.ofSeconds(20));
        this.client = RestClient.builder().baseUrl(url).requestFactory(f).build();
    }

    public boolean configure() {
        return StringUtils.hasText(cle);
    }

    public String devise() {
        return devise;
    }

    /** Crée la transaction et renvoie l'adresse de la page de paiement Paystack. */
    public String initialiser(String email, long montant, String reference, String retour, Map<String, Object> metadata) {
        exigerConfiguration();
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("email", email);
        corps.put("amount", montant * sousUnites);
        corps.put("currency", devise);
        corps.put("reference", reference);
        corps.put("callback_url", retour);
        corps.put("metadata", metadata);
        JsonNode r = appel(() -> client.post().uri("/transaction/initialize").header("Authorization", "Bearer " + cle)
                .contentType(MediaType.APPLICATION_JSON).body(corps).retrieve().body(JsonNode.class));
        String url = r.path("data").path("authorization_url").asText(null);
        if (!r.path("status").asBoolean(false) || url == null) {
            throw new IllegalStateException("Paystack a refusé le paiement : " + r.path("message").asText("réponse inattendue") + ".");
        }
        return url;
    }

    /** Interroge Paystack sur une transaction (ne jamais se fier au seul retour du navigateur). */
    public Transaction verifier(String reference) {
        exigerConfiguration();
        JsonNode r = appel(() -> client.get().uri("/transaction/verify/{ref}", reference).header("Authorization", "Bearer " + cle)
                .retrieve().body(JsonNode.class));
        return lire(r.path("data"));
    }

    /** Transaction contenue dans une notification déjà authentifiée (événement charge.success). */
    public Transaction lire(JsonNode d) {
        return new Transaction(d.path("reference").asText(null), d.path("status").asText(""),
                d.path("amount").asLong(0) / sousUnites, d.path("currency").asText(""), d.path("channel").asText(""), d.path("metadata"));
    }

    /** Signature HMAC-SHA512 du corps avec la clé secrète, envoyée par Paystack dans l'en-tête x-paystack-signature. */
    public boolean signatureValide(byte[] corps, String signature) {
        if (!configure() || signature == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(cle.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] attendu = HexFormat.of().formatHex(mac.doFinal(corps)).getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(attendu, signature.trim().toLowerCase().getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            return false;
        }
    }

    public JsonNode lireJson(byte[] corps) {
        try {
            return json.readTree(corps);
        } catch (Exception e) {
            throw new IllegalArgumentException("Notification illisible.");
        }
    }

    private void exigerConfiguration() {
        if (!configure()) {
            throw new IllegalStateException("Le paiement en ligne n'est pas encore configuré par l'établissement.");
        }
    }

    private JsonNode appel(java.util.function.Supplier<JsonNode> requete) {
        try {
            JsonNode r = requete.get();
            if (r == null) {
                throw new IllegalStateException("Paystack n'a pas répondu.");
            }
            return r;
        } catch (RestClientResponseException e) {
            String message = "";
            try {
                message = json.readTree(e.getResponseBodyAsString()).path("message").asText("");
            } catch (Exception ignore) {
                // corps non JSON
            }
            log.warn("Paystack : {} {}", e.getStatusCode(), message);
            throw new IllegalStateException("Paystack a refusé la demande" + (message.isBlank() ? "." : " : " + message + "."));
        } catch (RestClientException e) {
            log.warn("Paystack injoignable : {}", e.getMessage());
            throw new IllegalStateException("Paystack est injoignable pour le moment. Réessayez dans quelques minutes.");
        }
    }
}
