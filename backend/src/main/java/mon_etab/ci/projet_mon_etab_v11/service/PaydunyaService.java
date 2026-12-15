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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Paiement en ligne par PayDunya (Mobile Money, carte) : création de la facture et de sa page de paiement,
 * confirmation d'une facture et contrôle des notifications. Les clés viennent de PAYDUNYA_MASTER_KEY,
 * PAYDUNYA_PRIVATE_KEY et PAYDUNYA_TOKEN ; sans elles, le paiement en ligne est indisponible.
 * PAYDUNYA_MODE=live utilise l'API de production, toute autre valeur l'API de test (sandbox).
 */
@Service
@Slf4j
public class PaydunyaService {

    /** Facture confirmée auprès de PayDunya ; montant en FCFA. */
    public record Facture(String token, String statut, long montant, JsonNode donnees) {
        public boolean payee() {
            return "completed".equals(statut);
        }
    }

    private final String master;
    private final String cle;
    private final String jeton;
    private final boolean production;
    private final RestClient client;
    private final ObjectMapper json;

    public PaydunyaService(@Value("${paydunya.master-key:}") String master,
                           @Value("${paydunya.private-key:}") String cle,
                           @Value("${paydunya.token:}") String jeton,
                           @Value("${paydunya.mode:test}") String mode,
                           @Value("${paydunya.base-url:https://app.paydunya.com}") String url,
                           ObjectMapper json) {
        this.master = master == null ? "" : master.trim();
        this.cle = cle == null ? "" : cle.trim();
        this.jeton = jeton == null ? "" : jeton.trim();
        this.production = "live".equalsIgnoreCase(mode == null ? "" : mode.trim());
        this.json = json;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(10));
        f.setReadTimeout(Duration.ofSeconds(30));
        this.client = RestClient.builder().baseUrl(url + (production ? "/api" : "/sandbox-api") + "/v1/checkout-invoice")
                .requestFactory(f)
                .defaultHeader("PAYDUNYA-MASTER-KEY", this.master)
                .defaultHeader("PAYDUNYA-PRIVATE-KEY", this.cle)
                .defaultHeader("PAYDUNYA-TOKEN", this.jeton)
                .build();
    }

    public boolean configure() {
        return StringUtils.hasText(master) && StringUtils.hasText(cle) && StringUtils.hasText(jeton);
    }

    public boolean production() {
        return production;
    }

    /** Crée la facture et renvoie l'adresse de la page de paiement PayDunya (PayDunya ajoute ?token=… au retour). */
    public String creerFacture(long montant, String description, String canal, Map<String, Object> client,
                               String boutique, String retour, String notification, Map<String, Object> donnees) {
        exigerConfiguration();
        Map<String, Object> facture = new LinkedHashMap<>();
        facture.put("total_amount", montant);
        facture.put("description", description);
        if (StringUtils.hasText(canal)) {
            facture.put("channels", List.of(canal));
        }
        if (client != null && !client.isEmpty()) {
            facture.put("customer", client);
        }
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("invoice", facture);
        corps.put("store", Map.of("name", boutique));
        corps.put("custom_data", donnees);
        corps.put("actions", Map.of("cancel_url", retour, "return_url", retour, "callback_url", notification));
        JsonNode r = appel(() -> this.client.post().uri("/create").contentType(MediaType.APPLICATION_JSON).body(corps)
                .retrieve().body(JsonNode.class));
        String url = r.path("response_text").asText(null);
        if (!"00".equals(r.path("response_code").asText()) || url == null || !url.startsWith("http")) {
            throw new IllegalStateException("PayDunya a refusé le paiement : " + r.path("response_text").asText("réponse inattendue") + ".");
        }
        return url;
    }

    /** Interroge PayDunya sur une facture (ne jamais se fier au seul retour du navigateur ni à la notification). */
    public Facture confirmer(String token) {
        exigerConfiguration();
        JsonNode r = appel(() -> client.get().uri("/confirm/{token}", token).retrieve().body(JsonNode.class));
        return lire(token, r);
    }

    public Facture lire(String token, JsonNode r) {
        return new Facture(token, r.path("status").asText(""), Math.round(r.path("invoice").path("total_amount").asDouble(0)),
                donnees(r.path("custom_data")));
    }

    /** Les notifications de PayDunya portent le SHA-512 de la clé principale, en hexadécimal. */
    public boolean empreinteValide(String empreinte) {
        if (!configure() || empreinte == null) {
            return false;
        }
        try {
            byte[] attendu = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(master.getBytes(StandardCharsets.UTF_8)))
                    .getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(attendu, empreinte.trim().toLowerCase().getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            return false;
        }
    }

    private JsonNode donnees(JsonNode d) {
        if (d != null && d.isTextual()) {
            try {
                return json.readTree(d.asText());
            } catch (Exception e) {
                return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
            }
        }
        return d == null ? com.fasterxml.jackson.databind.node.MissingNode.getInstance() : d;
    }

    /** Message compréhensible par un parent pour les refus connus de PayDunya. */
    public static String traduire(String message) {
        String m = message == null ? "" : message.toLowerCase(java.util.Locale.ROOT);
        if (m.contains("blocked")) {
            return "Le paiement en ligne est momentanément indisponible (compte PayDunya de l'établissement bloqué). Réglez à la caisse ou réessayez plus tard.";
        }
        if (m.contains("sandbox")) {
            return "Le paiement en ligne est momentanément indisponible (mode test PayDunya désactivé). Réglez à la caisse ou réessayez plus tard.";
        }
        if (m.contains("key") || m.contains("token")) {
            return "Le paiement en ligne est mal configuré par l'établissement (clés PayDunya refusées). Réglez à la caisse en attendant.";
        }
        String detail = message == null ? "" : message.strip().replaceAll("[.\\s]+$", "");
        return "PayDunya a refusé la demande" + (detail.isEmpty() ? "." : " : " + detail + ".");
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
                throw new IllegalStateException("PayDunya n'a pas répondu.");
            }
            return r;
        } catch (RestClientResponseException e) {
            String message = "";
            try {
                JsonNode b = json.readTree(e.getResponseBodyAsString());
                message = b.path("response_text").asText(b.path("description").asText(""));
            } catch (Exception ignore) {
                // corps non JSON
            }
            log.warn("PayDunya : {} {}", e.getStatusCode(), message);
            throw new IllegalStateException(traduire(message));
        } catch (RestClientException e) {
            log.warn("PayDunya injoignable : {}", e.getMessage());
            throw new IllegalStateException("PayDunya est injoignable pour le moment. Réessayez dans quelques minutes.");
        }
    }
}
