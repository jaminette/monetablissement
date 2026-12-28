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
 * confirmation d'une facture et contrôle des notifications.
 * <p>
 * Chaque établissement encaisse sur son propre compte PayDunya : ses clés sont saisies dans le back-office de la
 * plateforme (table {@code comptes_paydunya}). Les clés de l'environnement (PAYDUNYA_MASTER_KEY, PAYDUNYA_PRIVATE_KEY,
 * PAYDUNYA_TOKEN, PAYDUNYA_MODE=live ou test) restent celles de l'établissement n° 1 tant qu'il n'a pas les siennes.
 * Sans clés, le paiement en ligne de l'établissement est indisponible.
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

    /** Clés d'un compte PayDunya. */
    public record Cles(String master, String cle, String jeton, boolean production) {
        public boolean completes() {
            return StringUtils.hasText(master) && StringUtils.hasText(cle) && StringUtils.hasText(jeton);
        }
    }

    private static final Cles AUCUNE = new Cles("", "", "", false);

    /** Clés de l'environnement : établissement n° 1. */
    private final Cles environnement;
    private final String url;
    private final ObjectMapper json;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final SimpleClientHttpRequestFactory fabrique;
    private final mon_etab.ci.projet_mon_etab_v11.config.Chiffrement chiffrement;

    @org.springframework.beans.factory.annotation.Autowired
    public PaydunyaService(@Value("${paydunya.master-key:}") String master,
                           @Value("${paydunya.private-key:}") String cle,
                           @Value("${paydunya.token:}") String jeton,
                           @Value("${paydunya.mode:test}") String mode,
                           @Value("${paydunya.base-url:https://app.paydunya.com}") String url,
                           ObjectMapper json,
                           org.springframework.beans.factory.ObjectProvider<org.springframework.jdbc.core.JdbcTemplate> jdbc,
                           mon_etab.ci.projet_mon_etab_v11.config.Chiffrement chiffrement) {
        this.chiffrement = chiffrement;
        this.environnement = new Cles(master == null ? "" : master.trim(), cle == null ? "" : cle.trim(),
                jeton == null ? "" : jeton.trim(), "live".equalsIgnoreCase(mode == null ? "" : mode.trim()));
        this.url = url;
        this.json = json;
        this.jdbc = jdbc == null ? null : jdbc.getIfAvailable();
        this.fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(Duration.ofSeconds(10));
        fabrique.setReadTimeout(Duration.ofSeconds(30));
    }

    /** Sans base (tests unitaires) : seules les clés de l'environnement. */
    public PaydunyaService(String master, String cle, String jeton, String mode, String url, ObjectMapper json) {
        this(master, cle, jeton, mode, url, json, null, null);
    }

    /** Clés de l'établissement courant. */
    public Cles cles() {
        return cles(mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.actuel());
    }

    /** Clés d'un établissement : les siennes, sinon celles de l'environnement pour l'établissement n° 1. */
    public Cles cles(Long etablissement) {
        if (etablissement == null || etablissement <= 0) {
            return AUCUNE;
        }
        if (jdbc != null) {
            var lignes = jdbc.queryForList("select master_key, private_key, token, production from comptes_paydunya where etablissement_id = ?",
                    etablissement);
            if (!lignes.isEmpty()) {
                return lire(lignes.get(0));
            }
        }
        return etablissement == 1L ? environnement : AUCUNE;
    }

    public boolean configure() {
        return cles().completes();
    }

    public boolean production() {
        return cles().production();
    }

    private RestClient client(Cles c) {
        return RestClient.builder().baseUrl(url + (c.production() ? "/api" : "/sandbox-api") + "/v1/checkout-invoice")
                .requestFactory(fabrique)
                .defaultHeader("PAYDUNYA-MASTER-KEY", c.master())
                .defaultHeader("PAYDUNYA-PRIVATE-KEY", c.cle())
                .defaultHeader("PAYDUNYA-TOKEN", c.jeton())
                .build();
    }

    /** Crée la facture et renvoie l'adresse de la page de paiement PayDunya (PayDunya ajoute ?token=… au retour). */
    public String creerFacture(long montant, String description, String canal, Map<String, Object> client,
                               String boutique, String retour, String notification, Map<String, Object> donnees) {
        Cles c = exigerConfiguration();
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
        JsonNode r = appel(() -> client(c).post().uri("/create").contentType(MediaType.APPLICATION_JSON).body(corps)
                .retrieve().body(JsonNode.class));
        String url = r.path("response_text").asText(null);
        if (!"00".equals(r.path("response_code").asText()) || url == null || !url.startsWith("http")) {
            throw new IllegalStateException("PayDunya a refusé le paiement : " + r.path("response_text").asText("réponse inattendue") + ".");
        }
        return url;
    }

    /** Interroge PayDunya sur une facture (ne jamais se fier au seul retour du navigateur ni à la notification). */
    public Facture confirmer(String token) {
        Cles c = exigerConfiguration();
        JsonNode r = appel(() -> client(c).get().uri("/confirm/{token}", token).retrieve().body(JsonNode.class));
        return lire(token, r);
    }

    public Facture lire(String token, JsonNode r) {
        return new Facture(token, r.path("status").asText(""), Math.round(r.path("invoice").path("total_amount").asDouble(0)),
                donnees(r.path("custom_data")));
    }

    /** Les notifications de PayDunya portent le SHA-512 de la clé principale, en hexadécimal. */
    public boolean empreinteValide(String empreinte) {
        return correspond(environnement, empreinte);
    }

    /**
     * Établissement dont la clé principale correspond à l'empreinte d'une notification (null si aucun) :
     * la notification est ensuite traitée dans cet établissement, avec ses clés.
     */
    public Long etablissementDeNotification(String empreinte) {
        if (empreinte == null) {
            return null;
        }
        if (jdbc != null) {
            for (var l : jdbc.queryForList("select etablissement_id, master_key, private_key, token, production from comptes_paydunya")) {
                Cles c = lire(l);
                if (correspond(c, empreinte)) {
                    return ((Number) l.get("etablissement_id")).longValue();
                }
            }
        }
        return cles(1L) == environnement && correspond(environnement, empreinte) ? 1L : null;
    }

    /** Clés d'une ligne de comptes_paydunya, déchiffrées (aucune si elles sont illisibles : clé de chiffrement changée). */
    private Cles lire(Map<String, Object> l) {
        try {
            return new Cles(clair((String) l.get("master_key")), clair((String) l.get("private_key")), clair((String) l.get("token")),
                    Boolean.TRUE.equals(l.get("production")));
        } catch (IllegalStateException e) {
            log.error("Clés PayDunya de l'établissement {} illisibles : {}", l.get("etablissement_id"), e.getMessage());
            return AUCUNE;
        }
    }

    private String clair(String v) {
        return chiffrement == null ? v : chiffrement.dechiffrer(v);
    }

    private static boolean correspond(Cles c, String empreinte) {
        if (!c.completes() || empreinte == null) {
            return false;
        }
        try {
            byte[] attendu = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(c.master().getBytes(StandardCharsets.UTF_8)))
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

    private Cles exigerConfiguration() {
        Cles c = cles();
        if (!c.completes()) {
            throw new IllegalStateException("Le paiement en ligne n'est pas encore configuré par l'établissement.");
        }
        return c;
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
