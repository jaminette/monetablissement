package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankIntegrationServiceImpl implements BankIntegrationService {
    // WebClient injecté (configuré ailleurs, probablement avec une baseUrl vers la banque)
    private final WebClient bankWebClient;

    // Les endpoints (URI) de l’API bancaire sont injectés depuis application.properties
    @Value("${bank.api.get-banks:/public/banks/}")
    private String listBanksEndpoint;

    @Value("${bank.api.open-account:/accounts}")
    private String openAccountEndpoint;

    @Value("${bank.api.open-personal-account:/accounts/personal}")
    private String openPersonalAccountEndpoint;

    @Value("${bank.api.balance:/accounts/{accountId}/balance}")
    private String balanceEndpoint;

    @Value("${bank.api.transactions:/accounts/{accountId}/transactions}")
    private String transactionsEndpoint;

    @Value("${bank.api.payments:/payments/process}")
    private String paymentsEndpoint;

    @Value("${bank.api.account-by-person:/accounts/person/{personId}}")
    private String accountByPersonEndpoint;

    @Value("${bank.api.account:/accounts/{accountId}}")
    private String accountEndpoint;

    @Value("${bank.api.public-create-account:/public/accounts/create/}")
    private String publicCreateAccountEndpoint;

    @Value("${bank.api.integration.salary-payment-bulk:/integration/establishments/transactions/salary-payment-bulk/}")
    private String salaryPaymentBulkEndpoint;

    // Option pour aliaser l'email dès la première tentative (évite un 1er aller-retour 500)
    @Value("${bank.public.always-alias:false}")
    private boolean alwaysAliasFirst;

    @Value("${bank.public.retry-alias-on-duplicate:false}")
    private boolean retryAliasOnDuplicate;

    // API privée d'intégration: création de compte établissement
    @Value("${bank.api.integration.establishment-create:/integration/establishments/create/}")
    private String establishmentCreateEndpoint;

    @Value("${bank.api.integration.teacher-create:/integration/establishments/teachers/create/}")
    private String teacherCreateEndpoint;

    // API privée d'intégration: création de compte élève
    @Value("${bank.api.integration.student-create:/integration/establishments/students/create/}")
    private String studentCreateEndpoint;

    @Value("${bank.api.integration.balance-by-account-number:/integration/establishments/accounts/balance/}")
    private String integrationBalanceByNumberEndpoint;

    @Value("${bank.api.integration.establishment-balance:/integration/establishments/accounts/establishment-balance/}")
    private String integrationEstablishmentBalanceEndpoint;

    @Value("${bank.api.integration.transaction-history:/integration/establishments/accounts/transaction-history/}")
    private String integrationTransactionsByNumberEndpoint;

    @Value("${bank.api.v1.customers:/v1/customers/}")
    private String v1CustomersEndpoint;

    @Value("${bank.api.v1.transactions:/v1/transactions/}")
    private String v1TransactionsEndpoint;

    @Value("${bank.api.integration.scholarship-payment:/integration/establishments/transactions/scholarship-payment/}")
    private String integrationScholarshipPaymentEndpoint;


    @Value("${bank.api.bearer-token:}")
    private String bankBearerToken; // si l’endpoint exige Bearer

    @Value("${bank.api.login:/auth/login/}")
    private String loginEndpoint;

    @Value("${bank.api.auth.email:}")
    private String bankAuthEmail;

    @Value("${bank.api.auth.password:}")
    private String bankAuthPassword;

    @Value("${bank.school.account-id:}")
    private String schoolAccountIdProp;

    @Value("${bank.parent.account-id.override:}")
    private String parentAccountIdProp;

    @Value("${bank.api.integration.tuition-payment:/integration/establishments/transactions/tuition-payment/}")
    private String integrationTuitionPaymentEndpoint;

    @Value("${bank.establishment.account-number:}")
    private String establishmentAccountNumber;

    @Value("${bank.school.account-number:}")
    private String schoolAccountNumber;

    @Value("${bank.establishment.id:}")
    private String establishmentId;







    private String obtainToken() {
        try {
            // 1re tentative: email/password
            java.util.Map<String, Object> bodyEmail = new java.util.HashMap<>();
            bodyEmail.put("email", bankAuthEmail);
            bodyEmail.put("password", bankAuthPassword);

            String token = doLoginAndExtractToken(bodyEmail);
            if (token != null && !token.isBlank()) return token;

            // 2e tentative: username/password (certains backends exigent 'username')
            java.util.Map<String, Object> bodyUsername = new java.util.HashMap<>();
            bodyUsername.put("username", bankAuthEmail);
            bodyUsername.put("password", bankAuthPassword);

            token = doLoginAndExtractToken(bodyUsername);
            if (token != null && !token.isBlank()) return token;

            log.error("[BANK] obtainToken(): aucune des tentatives (email/username) n'a fourni de token.");
            return null;
        } catch (Exception e) {
            log.error("Login API banque échoué", e);
            return null;
        }
    }

    private String doLoginAndExtractToken(java.util.Map<String, Object> loginBody) {
        try {
            // Normaliser l'URL de login pour Django (APPEND_SLASH=True)
            String lp = (loginEndpoint == null || loginEndpoint.isBlank()) ? "/auth/login/" : loginEndpoint;
            final String loginPathFinal = lp.endsWith("/") ? lp : lp + "/";

            String json = bankWebClient.post()
                    .uri(uriBuilder -> uriBuilder.path(loginPathFinal).build()) // relatif à baseUrl
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .bodyValue(loginBody)
                    .exchangeToMono(resp -> {
                        if (resp.statusCode().is2xxSuccessful()) {
                            return resp.bodyToMono(String.class);
                        }
                        return resp.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .flatMap(body -> {
                                    log.error("[BANK] login HTTP {} - {}", resp.statusCode().value(), body);
                                    return reactor.core.publisher.Mono.error(
                                            new RuntimeException("LOGIN " + resp.statusCode().value() + " - " + body));
                                });
                    })
                    .block();

            if (json == null || json.isBlank()) {
                log.error("[BANK] login réponse vide");
                return null;
            }

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var node = mapper.readTree(json);

            String token = null;
            if (node.hasNonNull("access")) token = node.get("access").asText();
            else if (node.hasNonNull("token")) token = node.get("token").asText();
            else if (node.hasNonNull("jwt")) token = node.get("jwt").asText();
            else if (node.has("data") && node.get("data").hasNonNull("token")) token = node.get("data").get("token").asText();
            else if (node.has("data") && node.get("data").hasNonNull("access")) token = node.get("data").get("access").asText();

            if (token == null || token.isBlank()) {
                log.error("[BANK] login: token non trouvé dans la réponse: {}", json);
            }
            return token;
        } catch (Exception e) {
            log.error("[BANK] doLoginAndExtractToken() erreur: {}", e.getMessage());
            return null;
        }
    }

    private boolean ensureToken() {
        if (bankBearerToken != null && !bankBearerToken.isBlank()) return true;
        if (bankAuthEmail == null || bankAuthEmail.isBlank() || bankAuthPassword == null || bankAuthPassword.isBlank()) {
            log.warn("Identifiants API banque manquants (bank.api.auth.email / bank.api.auth.password)");
            return false;
        }
        String t = obtainToken();
        if (t != null && !t.isBlank()) {
            this.bankBearerToken = t; // cache en mémoire
            log.info("[BANK] Bearer obtenu via /auth/login/");
            return true;
        }
        return false;
    }

    /**
     * Appelle l'API v1 /customers/ (création de client).
     * - Normalise l'email
     * - Ajoute Bearer si présent
     * - Retourne la réponse JSON brut dans une Map
     */
    @Override
    public java.util.Map<String, Object> createCustomerV1(java.util.Map<String, Object> payload) {
        try {
            if (payload != null && payload.get("email") != null) {
                payload.put("email", String.valueOf(payload.get("email")).trim().toLowerCase());
            }

            // S'assurer d'avoir un Bearer (login auto si besoin)
            ensureToken();
            log.info("[BANK] createCustomerV1 bearerPresent={}", bankBearerToken != null && !bankBearerToken.isBlank());
            log.info("[BANK] POST {} (v1 customers) keys={}", v1CustomersEndpoint, payload != null ? payload.keySet() : null);

            String json = bankWebClient
                    .post()
                    .uri(v1CustomersEndpoint)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                            h.setBearerAuth(bankBearerToken);
                        }
                    })
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) return java.util.Collections.emptyMap();
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules();
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> result = mapper.readValue(json, java.util.Map.class);
            return result != null ? result : java.util.Collections.emptyMap();

        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            int code = ex.getStatusCode().value();

            // Retry 1x si 401/403: token absent/expiré → login → rejouer
            if (code == 401 || code == 403) {
                try {
                    log.warn("createCustomerV1() HTTP {} → tentative de relogin puis retry", code);
                    if (ensureToken()) {
                        String jsonRetry = bankWebClient
                                .post()
                                .uri(v1CustomersEndpoint)
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                                .headers(h -> {
                                    if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                                        h.setBearerAuth(bankBearerToken);
                                    }
                                })
                                .bodyValue(payload)
                                .retrieve()
                                .bodyToMono(String.class)
                                .block();

                        if (jsonRetry == null || jsonRetry.isBlank()) return java.util.Collections.emptyMap();
                        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                        mapper.findAndRegisterModules();
                        @SuppressWarnings("unchecked")
                        java.util.Map<String, Object> result = mapper.readValue(jsonRetry, java.util.Map.class);
                        return result != null ? result : java.util.Collections.emptyMap();
                    }
                } catch (Exception retryErr) {
                    log.error("createCustomerV1() retry après login échoué", retryErr);
                }
            }

            String body = ex.getResponseBodyAsString();
            log.error("createCustomerV1() HTTP {} - {}", code, body);
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("status", code);
            err.put("error", body);
            return err;

        } catch (Exception e) {
            log.error("createCustomerV1() failed", e);
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("error", e.getMessage());
            return err;
        }
    }    /**
     * Récupère la liste des banques disponibles via l'API.
     */




    @Override
    public List<BankDTO> listBanks() {
        try {
            log.info("[BANK] GET {}", listBanksEndpoint);
            BankListResponseDTO page = bankWebClient
                    .get()
                    // Utiliser directement l'URI relative pour éviter les concaténations imprévues
                    .uri(listBanksEndpoint)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(), resp -> {
                        // HttpStatusCode (Spring 6) n'expose pas getReasonPhrase(); utiliser toString() ou value()
                        log.error("[BANK] listBanks() HTTP {}", resp.statusCode());
                        return resp.createException();
                    })
                    .bodyToMono(BankListResponseDTO.class)
                    .onErrorResume(ex -> {
                        log.error("Erreur lors de la récupération de la liste des banques", ex);
                        return Mono.just(new BankListResponseDTO());
                    })
                    .block(); // exécute en mode synchrone (bloquant)
            // Si pas de résultats → liste vide

            if (page == null || page.getResults() == null) {
                return Collections.emptyList();
            }
            // Convertit chaque banque reçue en BankDTO simplifié

            return page.getResults().stream()
                    .map(item -> BankDTO.builder()
                            .id(item.getId() != null ? String.valueOf(item.getId()) : null)
                            .name(item.getName())
                            .bic(item.getBank_code())
                            .swift(null)
                            .country(item.getCity())
                            .build())
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("listBanks() a échoué", e);
            return Collections.emptyList();
        }
    }
    /**
     * Crée un compte bancaire d'entreprise (corporate).
     */
    @Override
    public CreateAccountResponse createCorporateAccount(CreateCorporateAccountRequest request) {
        try {
            log.info("[BANK] POST {}", openAccountEndpoint);
            return bankWebClient
                    .post()
                    .uri(uriBuilder -> uriBuilder
                            .path(openAccountEndpoint)
                            .build())
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(CreateAccountResponse.class)
                    .block();
        } catch (Exception e) {
            log.error("createCorporateAccount() a échoué pour {}", request, e);
            return CreateAccountResponse.builder()
                    .status("FAILED")
                    .message(e.getMessage())
                    .build();
        }
    }

    /**
     * Crée un compte bancaire personnel.
     */
    @Override
    public CreateAccountResponse createPersonalAccount(CreateAccountRequest request) {
        try {
            log.info("[BANK] POST {}", openPersonalAccountEndpoint);
            return bankWebClient
                    .post()
                    .uri(uriBuilder -> uriBuilder
                            .path(openPersonalAccountEndpoint)
                            .build())
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(CreateAccountResponse.class)
                    .block();
        } catch (Exception e) {
            log.error("createPersonalAccount() a échoué pour {}", request, e);
            return CreateAccountResponse.builder()
                    .status("FAILED")
                    .message(e.getMessage())
                    .build();
        }
    }

    /**
     * Récupère le solde d’un compte bancaire donné (legacy GET par ACCOUNT-ID).
     */
    @Override
    public BalanceDTO getBalance(String accountId) {
        try {
            log.info("[BANK] GET {} (accountId={})", balanceEndpoint, accountId);
            return bankWebClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(balanceEndpoint)
                            .build(accountId))
                    .retrieve()
                    .bodyToMono(BalanceDTO.class)
                    .block();
        } catch (org.springframework.web.reactive.function.client.WebClientResponseException.NotFound nf) {
            // 404 attendu si on appelle l’endpoint legacy avec autre chose qu’un ACCOUNT-ID
            log.debug("getBalance() 404 pour accountId={} (probablement pas un ACCOUNT-ID).", accountId);
            return null;
        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            // Autres erreurs HTTP : log détaillé avec le corps de réponse
            log.error("getBalance() HTTP {} pour accountId={} - {}",
                    ex.getStatusCode().value(), accountId, ex.getResponseBodyAsString(), ex);
            return null;
        } catch (Exception e) {
            log.error("getBalance() a échoué pour accountId={}", accountId, e);
            return null;
        }
    }
    /**
     * Récupère la liste des transactions d’un compte (avec filtres : pagination, date).
     */
    @Override
    public List<TransactionDTO> getTransactions(String accountId, Integer page, Integer size, String from, String to) {
        try {
            log.info("[BANK] GET {} (accountId={}, page={}, size={}, from={}, to={})", transactionsEndpoint, accountId, page, size, from, to);
            return bankWebClient
                    .get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path(transactionsEndpoint);
                        if (page != null) builder.queryParam("page", page);
                        if (size != null) builder.queryParam("size", size);
                        if (from != null && !from.isBlank()) builder.queryParam("from", from);
                        if (to != null && !to.isBlank()) builder.queryParam("to", to);
                        return builder.build(accountId);
                    })
                    .retrieve()
                    .bodyToFlux(TransactionDTO.class)
                    .collectList()
                    .blockOptional()
                    .orElse(Collections.emptyList());
        } catch (Exception e) {
            log.error("getTransactions() a échoué pour accountId={}", accountId, e);
            return Collections.emptyList();
        }
    }

    /**
     * Effectue un paiement avec un mécanisme d'idempotence (évite les doublons).
     */
    @Override
    public PaymentResponse processPayment(PaymentRequest request) {
        try {
            String idempotencyKey = request.getIdempotencyKey() != null ? request.getIdempotencyKey() : UUID.randomUUID().toString();
            log.info("[BANK] POST {} (idempotency)", paymentsEndpoint);
            return bankWebClient
                    .post()
                    .uri(uriBuilder -> uriBuilder
                            .path(paymentsEndpoint)
                            .build())
                    .header("Idempotency-Key", idempotencyKey)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(PaymentResponse.class)
                    .block();
        } catch (Exception e) {
            log.error("processPayment() a échoué pour {}", request, e);
            return PaymentResponse.builder()
                    .status("FAILED")
                    .message(e.getMessage())
                    .build();
        }
    }

    /**
     * Création de compte personnel via l'API publique de la banque.
     */
    @Override
    public CreateAccountResponse createPersonalAccountPublic(Map<String, Object> payload) {
        String url = publicCreateAccountEndpoint;
        log.info("[BANK] POST {} (public create account) payloadKeys={}", url, payload.keySet());

        return bankWebClient.post()
                .uri(url)
                .bodyValue(payload)
                .exchangeToMono(resp -> {
                    // Base response object
                    CreateAccountResponse out = new CreateAccountResponse();

                    // Status
                    out.setSuccess(resp.statusCode().is2xxSuccessful());
                    out.setStatus(String.valueOf(resp.statusCode().value()));

                    // 1) Essayer d’extraire via headers
                    var location = resp.headers().asHttpHeaders().getFirst("Location");
                    var xAccNum  = resp.headers().asHttpHeaders().getFirst("X-Account-Number");
                    if (xAccNum != null && !xAccNum.isBlank()) {
                        out.setAccountNumber(xAccNum);
                    }
                    if (location != null) {
                        // Souvent: .../public/accounts/{accountNumber}/
                        String[] parts = location.split("/");
                        String last = parts.length > 0 ? parts[parts.length - 1] : null;
                        if (last != null && !last.isBlank()) {
                            out.setAccountNumber(last);
                        }
                    }

                    // 2) Lire le corps en String puis tenter un parse tolérant
                    return resp.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(body -> {
                                try {
                                    if (body != null && !body.isBlank()) {
                                        // Log une fois pour debug
                                        log.debug("[BANK][create-public] rawBody={}", body);

                                        // Parse tolérant
                                        com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
                                        com.fasterxml.jackson.databind.JsonNode root = om.readTree(body);

                                        // Aplat: { account_number: "...", account_id: "..." }
                                        if (root.hasNonNull("account_number") && out.getAccountNumber() == null) {
                                            out.setAccountNumber(root.get("account_number").asText());
                                        }
                                        if (root.hasNonNull("account_id") && out.getAccountId() == null) {
                                            out.setAccountId(root.get("account_id").asText());
                                        }
                                        if (root.hasNonNull("message") && out.getMessage() == null) {
                                            out.setMessage(root.get("message").asText());
                                        }
                                        if (root.hasNonNull("success") && out.getSuccess() == null) {
                                            out.setSuccess(root.get("success").asBoolean());
                                        }

                                        // Enveloppe: { data: { account_number: "...", account_id: "..." }, message: "...", ... }
                                        if (root.has("data") && root.get("data").isObject()) {
                                            var data = root.get("data");
                                            if (data.hasNonNull("account_number") && out.getAccountNumber() == null) {
                                                out.setAccountNumber(data.get("account_number").asText());
                                            }
                                            if (data.hasNonNull("account_id") && out.getAccountId() == null) {
                                                out.setAccountId(data.get("account_id").asText());
                                            }
                                        }
                                    }
                                } catch (Exception ignore) {
                                    // en cas d’échec de parse, on garde au moins headers + status
                                }
                                // Safety: message par défaut
// Message par défaut selon le statut
                                if (out.getMessage() == null) {
                                    boolean ok = Boolean.TRUE.equals(out.getSuccess());
                                    out.setMessage(ok ? "Compte créé" : "Échec de création du compte");
                                }
// Succès sans identifiants renvoyés (cas API publique)
                                if (Boolean.TRUE.equals(out.getSuccess())
                                        && (out.getAccountNumber() == null || out.getAccountNumber().isBlank())
                                        && (out.getAccountId() == null || out.getAccountId().isBlank())) {
                                    out.setMessage(out.getMessage() + " (identifiant non renvoyé par la banque)");
                                }                                return out;
                            });
                })
                .block();
    }    /**
     * Création d'un compte bancaire d'établissement via l'API privée d'intégration.
     */
    @Override
    public CreateAccountResponse createEstablishmentAccount(CreateEstablishmentAccountRequest request) {
        try {
            log.info("[BANK] POST {} (integration create establishment)", establishmentCreateEndpoint);
            return bankWebClient
                    .post()
                    .uri(establishmentCreateEndpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .exchangeToMono(resp -> {
                        // Essayer d'extraire l'accountId depuis les en-têtes (Location / X-Account-Id)
                        String headerAccountId = null;
                        try {
                            var headers = resp.headers().asHttpHeaders();
                            String location = headers.getFirst("Location");
                            if (location != null && !location.isBlank()) {
                                // Exemple: /api/accounts/ACC-12345 -> prendre le dernier segment
                                int idx = location.lastIndexOf('/');
                                if (idx >= 0 && idx + 1 < location.length()) {
                                    headerAccountId = location.substring(idx + 1).trim();
                                }
                            }
                            if ((headerAccountId == null || headerAccountId.isBlank())) {
                                String xAcc = headers.getFirst("X-Account-Id");
                                if (xAcc != null && !xAcc.isBlank()) headerAccountId = xAcc.trim();
                            }
                        } catch (Exception ignored) { }
                        final String headerIdFinal = headerAccountId; // capturable par les lambdas internes
                        if (resp.statusCode().is2xxSuccessful()) {
                            return resp.bodyToMono(String.class)
                                    .defaultIfEmpty("")
                                    .map(body -> {
                                        try {
                                            // 1) Tentative de mapping direct
                                            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                                            CreateAccountResponse direct = mapper.readValue(body, CreateAccountResponse.class);
                                            if (direct != null && direct.getAccountId() != null && !direct.getAccountId().isBlank()) {
                                                return direct;
                                            }
                                            // 2) Extraction depuis data{...}
                                            com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(body);
                                            com.fasterxml.jackson.databind.JsonNode data = root.get("data");
                                            String accountId = data != null && data.hasNonNull("account_id") ? data.get("account_id").asText() : null;
                                            String accountNumber = data != null && data.hasNonNull("account_number") ? data.get("account_number").asText() : null;
                                            String status = root.hasNonNull("status") ? root.get("status").asText() : null;
                                            String message = root.hasNonNull("message") ? root.get("message").asText() : null;
                                            Boolean success = root.has("success") && !root.get("success").isNull() ? root.get("success").asBoolean() : null;
                                            // 3) Si toujours pas d'ID, tenter depuis les en-têtes
                                            if ((accountId == null || accountId.isBlank()) && headerIdFinal != null && !headerIdFinal.isBlank()) {
                                                accountId = headerIdFinal;
                                            }
                                            // 4) Si toujours rien, considérer le 2xx comme succès "sans ID" et logger les en-têtes pour diagnostic
                                            if (accountId == null || accountId.isBlank()) {
                                                try {
                                                    var headers = resp.headers().asHttpHeaders();
                                                    log.warn("[BANK] 2xx sans account_id dans le body ni header. Headers={} Body='{}'", headers, body);
                                                } catch (Exception ignored) {}
                                                if (success == null) success = true; // on valide le succès pour l'UX
                                                if (message == null || message.isBlank()) message = "Created";
                                            }
                                            return CreateAccountResponse.builder()
                                                    .accountId(accountId)
                                                    .accountNumber(accountNumber)
                                                    .status(status)
                                                    .message(message)
                                                    .success(success)
                                                    .build();
                                        } catch (Exception mapEx) {
                                            log.warn("[BANK] createEstablishmentAccount() parse body 2xx failed: {}", mapEx.getMessage());
                                            // Fallback: si on a un ID en en-tête, le renvoyer malgré tout
                                            if (headerIdFinal != null && !headerIdFinal.isBlank()) {
                                                return CreateAccountResponse.builder().accountId(headerIdFinal).status("CREATED").message("Created").success(true).build();
                                            }
                                            // Dernier recours: marquer success=true pour éviter un faux échec côté UI
                                            return CreateAccountResponse.builder().message("Created").status("CREATED").success(true).build();
                                        }
                                    });
                        } else {
                            return resp.bodyToMono(String.class)
                                    .defaultIfEmpty("")
                                    .flatMap(body -> {
                                        log.error("[BANK] createEstablishmentAccount() HTTP {} body={}", resp.statusCode(), body);
                                        return Mono.error(new RuntimeException("HTTP " + resp.statusCode().value() + " - " + body));
                                    });
                        }
                    })
                    .block();
        } catch (Exception e) {
            log.error("createEstablishmentAccount() a échoué pour {}", request, e);
            return CreateAccountResponse.builder()
                    .status("FAILED")
                    .message(e.getMessage())
                    .build();
        }
    }

    @Override
    public CreateAccountResponse createTeacherAccount(CreateTeacherAccountRequest request) {
        try {
            log.info("[BANK] POST {} (integration create teacher)", teacherCreateEndpoint);
            return bankWebClient
                    .post()
                    .uri(teacherCreateEndpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .exchangeToMono(resp -> {
                        if (resp.statusCode().is2xxSuccessful()) {
                            return resp.bodyToMono(CreateAccountResponse.class);
                        } else {
                            return resp.bodyToMono(String.class)
                                    .defaultIfEmpty("")
                                    .flatMap(body -> {
                                        log.error("[BANK] createTeacherAccount() HTTP {} body={}", resp.statusCode(), body);
                                        return reactor.core.publisher.Mono.error(
                                                new RuntimeException("HTTP " + resp.statusCode().value() + " - " + body)
                                        );
                                    });
                        }
                    })
                    .block();
        } catch (Exception e) {
            log.error("createTeacherAccount() a échoué pour {}", request, e);
            return CreateAccountResponse.builder()
                    .status("FAILED")
                    .message(e.getMessage())
                    .build();
        }
    }

    @Override
    public CreateAccountResponse createStudentAccount(CreateStudentAccountRequest request) {
        try {
            log.info("[BANK] POST {} (integration create student)", studentCreateEndpoint);
            return bankWebClient
                    .post()
                    .uri(studentCreateEndpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .exchangeToMono(resp -> {
                        if (resp.statusCode().is2xxSuccessful()) {
                            return resp.bodyToMono(CreateAccountResponse.class);
                        } else {
                            return resp.bodyToMono(String.class)
                                    .defaultIfEmpty("")
                                    .flatMap(body -> {
                                        log.error("[BANK] createStudentAccount() HTTP {} body={}", resp.statusCode(), body);
                                        return Mono.error(new RuntimeException("HTTP " + resp.statusCode().value() + " - " + body));
                                    });
                        }
                    })
                    .block();
        } catch (Exception e) {
            log.error("createStudentAccount() a échoué pour {}", request, e);
            return CreateAccountResponse.builder()
                    .status("FAILED")
                    .message(e.getMessage())
                    .build();
        }
    }

    /**
     * Solde via API d'intégration (POST) à partir du numéro de compte.
     *
     * @param accountNumber
     */
    @Override
    public BalanceDTO getIntegrationBalanceByAccountNumber(String accountNumber) {
        try {
            log.info("[BANK] POST {} (account_number={})", integrationBalanceByNumberEndpoint, accountNumber);

            var body = java.util.Map.of("account_number", accountNumber);

            String json = bankWebClient
                    .post()
                    .uri(integrationBalanceByNumberEndpoint)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                            h.setBearerAuth(bankBearerToken);
                        }
                        // Si vous utilisez plutôt X-API-Key :
                        // if (bankApiKey != null && !bankApiKey.isBlank()) h.set("X-API-Key", bankApiKey);
                    })
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) return null;

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules(); // pour OffsetDateTime
            var root = mapper.readTree(json);
            var data = (root != null) ? root.get("data") : null;
            if (data == null || data.isNull()) return null;

            Double current = data.hasNonNull("current_balance") ? data.get("current_balance").asDouble() : null;
            String currency = data.hasNonNull("currency") ? data.get("currency").asText() : null;

            java.time.OffsetDateTime updatedAt = null;
            try {
                if (data.hasNonNull("last_transaction_date")) {
                    updatedAt = java.time.OffsetDateTime.parse(data.get("last_transaction_date").asText());
                } else if (data.hasNonNull("opening_date")) {
                    updatedAt = java.time.OffsetDateTime.parse(data.get("opening_date").asText());
                }
            } catch (Exception ignored) {}

            return BalanceDTO.builder()
                    .balance(current)
                    .currency(currency)
                    .updatedAt(updatedAt)
                    .build();

        } catch (Exception e) {
            log.error("getIntegrationBalanceByAccountNumber() failed for {}", accountNumber, e);
            return null;
        }
    }



    public BalanceDTO getIntegrationEstablishmentBalanceByEstablishmentId(String establishmentId) {
        try {
            log.info("[BANK] POST {} (establishment_id={})", integrationEstablishmentBalanceEndpoint, establishmentId);
            var body = java.util.Map.of("establishment_id", establishmentId);

            String json = bankWebClient.post()
                    .uri(integrationEstablishmentBalanceEndpoint)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) return null;

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var root = mapper.readTree(json);
            var data = (root != null) ? root.get("data") : null;
            if (data == null || data.isNull()) return null;

            Double current = data.hasNonNull("current_balance") ? data.get("current_balance").asDouble() : null;
            String currency = data.hasNonNull("currency") ? data.get("currency").asText() : null;

            java.time.OffsetDateTime updatedAt = null;
            try {
                if (data.hasNonNull("last_transaction_date")) {
                    updatedAt = java.time.OffsetDateTime.parse(data.get("last_transaction_date").asText());
                } else if (data.hasNonNull("opening_date")) {
                    updatedAt = java.time.OffsetDateTime.parse(data.get("opening_date").asText());
                }
            } catch (Exception ignored) {}

            return BalanceDTO.builder()
                    .balance(current)
                    .currency(currency)
                    .updatedAt(updatedAt)
                    .build();
        } catch (Exception e) {
            log.error("getIntegrationEstablishmentBalanceByEstablishmentId() failed for {}", establishmentId, e);
            return null;
        }
    }

    /**
     * Paie des enseignants en lot (bulk) pour un établissement donné.
     *
     * @param establishmentId ex: "EST-2025-001"
     * @param month           libellé du mois, ex: "Janvier 2025"
     */
    @Override
    public SalaryPaymentBulkResponse processTeachersSalaryBulk(String establishmentId, String month) {
        try {
            log.info("[BANK] POST {} (establishment_id={}, month={})", salaryPaymentBulkEndpoint, establishmentId, month);

            // Assurer le token si l'API privée l'exige (ne plante pas si non requis)
            ensureToken();

            Map<String, Object> body = new java.util.HashMap<>();
            body.put("establishment_id", establishmentId);
            body.put("month", month);

            String json = bankWebClient
                    .post()
                    .uri(salaryPaymentBulkEndpoint)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                            h.setBearerAuth(bankBearerToken);
                        }
                    })
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) {
                var resp = new SalaryPaymentBulkResponse();
                resp.setSuccess(false);
                resp.setMessage("Réponse vide du serveur");
                return resp;
            }

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules();
            return mapper.readValue(json, SalaryPaymentBulkResponse.class);

        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            String body = ex.getResponseBodyAsString();
            log.error("processTeachersSalaryBulk() HTTP {} pour establishmentId={}, month={} - {}",
                    ex.getStatusCode().value(), establishmentId, month, body);

            var resp = new SalaryPaymentBulkResponse();
            resp.setSuccess(false);
            try {
                var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                var node = mapper.readTree(body == null ? "" : body);
                String message = null;
                if (node != null) {
                    if (node.hasNonNull("message")) message = node.get("message").asText();
                    else if (node.hasNonNull("detail")) message = node.get("detail").asText();
                    else if (node.has("errors")) message = node.get("errors").toString();
                }
                resp.setMessage(message != null ? message : ("HTTP " + ex.getStatusCode().value()));
            } catch (Exception ignore) {
                resp.setMessage(body != null && !body.isBlank() ? body : ("HTTP " + ex.getStatusCode().value()));
            }
            return resp;

        } catch (Exception e) {
            log.error("processTeachersSalaryBulk() failed for establishmentId={}, month={}", establishmentId, month, e);
            var resp = new SalaryPaymentBulkResponse();
            resp.setSuccess(false);
            resp.setMessage("Erreur côté client: " + e.getMessage());
            return resp;
        }
    }


    @Override
    public List<TransactionDTO> getIntegrationTransactionsByAccountNumber(
            String accountNumber, String startDate, String endDate, String transactionType, Integer limit) {
        try {
            if (accountNumber == null || accountNumber.isBlank()) {
                log.warn("getIntegrationTransactionsByAccountNumber(): accountNumber manquant");
                return java.util.Collections.emptyList();
            }

            log.info("[BANK] GET {} (account_number={}, start={}, end={}, type={}, limit={})",
                    integrationTransactionsByNumberEndpoint, accountNumber, startDate, endDate, transactionType, limit);

            // Assurer le token si l'API privée l'exige
            ensureToken();

            String json = bankWebClient
                    .get()
                    .uri(uriBuilder -> {
                        var b = uriBuilder.path(integrationTransactionsByNumberEndpoint)
                                .queryParam("account_number", accountNumber);
                        if (startDate != null && !startDate.isBlank()) b.queryParam("start_date", startDate);
                        if (endDate != null && !endDate.isBlank()) b.queryParam("end_date", endDate);
                        if (transactionType != null && !transactionType.isBlank()) b.queryParam("transaction_type", transactionType);
                        if (limit != null) b.queryParam("limit", limit);
                        return b.build();
                    })
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                            h.setBearerAuth(bankBearerToken);
                        }
                    })
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) return java.util.Collections.emptyList();

            String preview = json.length() > 500 ? json.substring(0, 500) + "..." : json;
            log.debug("[BANK][TX] raw json preview: {}", preview);

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules(); // pour OffsetDateTime

            var root = mapper.readTree(json);
            com.fasterxml.jackson.databind.JsonNode arr = null;
            if (root != null) {
                if (root.isArray()) {
                    arr = root;
                } else if (root.has("results") && root.get("results").isArray()) {
                    arr = root.get("results");
                } else if (root.has("transactions") && root.get("transactions").isArray()) {
                    arr = root.get("transactions");
                } else if (root.has("data")) {
                    var data = root.get("data");
                    if (data.isArray()) arr = data;
                    else if (data.has("results") && data.get("results").isArray()) arr = data.get("results");
                    else if (data.has("transactions") && data.get("transactions").isArray()) arr = data.get("transactions");
                }
            }
            if (arr == null || !arr.isArray()) {
                log.warn("[BANK][TX] Aucun tableau de transactions détecté dans la réponse");
                return java.util.Collections.emptyList();
            }

            java.util.List<TransactionDTO> out = new java.util.ArrayList<>();
            for (var it : arr) {
                try {
                    out.add(mapper.convertValue(it, TransactionDTO.class));
                } catch (IllegalArgumentException ignore) {
                    TransactionDTO dto = new TransactionDTO();
                    if (it.hasNonNull("transaction_id")) dto.setId(it.get("transaction_id").asText());
                    else if (it.hasNonNull("id")) dto.setId(it.get("id").asText());
                    if (it.hasNonNull("type")) dto.setType(it.get("type").asText());
                    else if (it.hasNonNull("transaction_type")) dto.setType(it.get("transaction_type").asText());
                    if (it.hasNonNull("amount")) dto.setAmount(it.get("amount").asDouble());
                    else if (it.hasNonNull("total_paid")) dto.setAmount(it.get("total_paid").asDouble());
                    if (it.hasNonNull("currency")) dto.setCurrency(it.get("currency").asText());
                    String dateStr = null;
                    if (it.hasNonNull("date")) dateStr = it.get("date").asText();
                    else if (it.hasNonNull("transaction_date")) dateStr = it.get("transaction_date").asText();
                    else if (it.hasNonNull("timestamp")) dateStr = it.get("timestamp").asText();
                    if (dateStr != null && !dateStr.isBlank()) {
                        try { dto.setDate(java.time.OffsetDateTime.parse(dateStr)); } catch (Exception ignored2) {}
                    }
                    if (it.hasNonNull("status")) dto.setStatus(it.get("status").asText());
                    if (it.hasNonNull("description")) dto.setDescription(it.get("description").asText());
                    else if (it.hasNonNull("label")) dto.setDescription(it.get("label").asText());
                    if (it.hasNonNull("debit_account_id")) dto.setDebitAccountId(it.get("debit_account_id").asText());
                    if (it.hasNonNull("credit_account_id")) dto.setCreditAccountId(it.get("credit_account_id").asText());
                    out.add(dto);
                }
            }
            log.info("[BANK][TX] {} transaction(s) récupérée(s) pour {} de {} à {}", out.size(), accountNumber, startDate, endDate);
            return out;
        } catch (Exception e) {
            log.error("getIntegrationTransactionsByAccountNumber() failed for {}", accountNumber, e);
            return java.util.Collections.emptyList();
        }
    }


    @Override
    public Map<String, Object> processPaymentByAccountNumberV1(
            String transactionType,
            String amount,
            String debitAccountNumber,
            String creditAccountNumber,
            String description,
            String channel,
            String reference
    ) {
        try {
            // 1) S’assure d’avoir un Bearer (login auto si besoin)
            ensureToken();

            // 2) Résoudre les comptes en PK numériques si possible (la banque attend une clé primaire)
            Object debitValue = null;
            Object creditValue = null;

// Essai cast numérique direct depuis les paramètres
            if (debitAccountNumber != null && debitAccountNumber.trim().matches("^\\d+$")) {
                try { debitValue = Long.parseLong(debitAccountNumber.trim()); } catch (NumberFormatException ignored) {}
            }
            if (creditAccountNumber != null && creditAccountNumber.trim().matches("^\\d+$")) {
                try { creditValue = Long.parseLong(creditAccountNumber.trim()); } catch (NumberFormatException ignored) {}
            }

// 2.b Overrides de configuration (si fournis)
            if (debitValue == null && parentAccountIdProp != null && !parentAccountIdProp.isBlank()
                    && parentAccountIdProp.trim().matches("^\\d+$")) {
                try { debitValue = Long.parseLong(parentAccountIdProp.trim()); } catch (NumberFormatException ignored) {}
            }
            if (creditValue == null && schoolAccountIdProp != null && !schoolAccountIdProp.isBlank()
                    && schoolAccountIdProp.trim().matches("^\\d+$")) {
                try { creditValue = Long.parseLong(schoolAccountIdProp.trim()); } catch (NumberFormatException ignored) {}
            }

// 2.c Lookup si encore non numérique (si votre banque expose l’endpoint)
            if (debitValue == null && debitAccountNumber != null && !debitAccountNumber.isBlank()) {
                debitValue = resolveAccountIdByNumberV1(debitAccountNumber.trim());
            }
            if (creditValue == null && creditAccountNumber != null && !creditAccountNumber.isBlank()) {
                creditValue = resolveAccountIdByNumberV1(creditAccountNumber.trim());
            }

// 2.d Si toujours pas des nombres → erreur claire
            if (!(debitValue instanceof Number) || !(creditValue instanceof Number)) {
                var err = new java.util.HashMap<String, Object>();
                err.put("success", false);
                err.put("error", "Impossible de résoudre les IDs des comptes. Configurez bank.parent.account-id.override et bank.school.account-id, ou activez le lookup /v1/accounts/?account_number=...");
                err.put("debit_provided", debitAccountNumber);
                err.put("credit_provided", creditAccountNumber);
                return err;
            }

            // 3) Payload attendu par l’API banque (snake_case)
            var payload = new java.util.HashMap<String, Object>();
            payload.put("transaction_type", transactionType);
            payload.put("amount", amount); // string (ex: "02917322016.4")
            payload.put("debit_account", debitValue);   // PK numérique
            payload.put("credit_account", creditValue); // PK numérique
            if (description != null && !description.isBlank()) payload.put("description", description);
            if (channel != null && !channel.isBlank()) payload.put("channel", channel);
            if (reference != null && !reference.isBlank()) payload.put("reference", reference);

            log.info("[BANK] POST {} type={} amount={} debitId={} creditId={} ref={}",
                    v1TransactionsEndpoint, transactionType, amount, debitValue, creditValue, reference);

            String json = bankWebClient
                    .post()
                    .uri(uriBuilder -> uriBuilder.path(v1TransactionsEndpoint).build())
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                            h.setBearerAuth(bankBearerToken);
                        }
                    })
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) return java.util.Collections.emptyMap();

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules();
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> resp = mapper.readValue(json, java.util.Map.class);
            return (resp != null) ? resp : java.util.Collections.emptyMap();

        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("status", ex.getRawStatusCode());
            err.put("error", ex.getResponseBodyAsString());
            return err;
        } catch (Exception e) {
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("error", e.getMessage());
            return err;
        }
    }

    @Override
    public Map<String, Object> processTuitionPayment(
            String parentAccountNumber,
            String establishmentId,
            String studentId,
            Number amount,
            String academicYear,
            String period
    ) {
        try {
            // 1) Auth si nécessaire
            ensureToken();

            // 2) Payload attendu par l’API intégration
            var payload = new java.util.HashMap<String, Object>();
            payload.put("parent_account_number", parentAccountNumber);
            payload.put("establishment_id", establishmentId);
            payload.put("student_id", studentId);
            payload.put("amount", amount);            // Number (ex: 150000 ou BigDecimal)
            payload.put("academic_year", academicYear);
            payload.put("period", period);

            log.info("[BANK] POST {} parent={} etab={} student={} amount={} year={} period={}",
                    integrationTuitionPaymentEndpoint, parentAccountNumber, establishmentId, studentId, amount, academicYear, period);

            // 3) Exécution (premier essai)
            String json = bankWebClient
                    .post()
                    .uri(uriBuilder -> uriBuilder.path(integrationTuitionPaymentEndpoint).build())
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                            h.setBearerAuth(bankBearerToken);
                        }
                    })
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // 4) Réponse vide
            if (json == null || json.isBlank()) return java.util.Collections.emptyMap();

            // 5) Parsing
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules();
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> resp = mapper.readValue(json, java.util.Map.class);

            // 6) Normaliser le champ success si absent
            if (resp != null && !resp.containsKey("success")) {
                boolean inferredSuccess = false;
                Object status = resp.get("status");
                if (status instanceof String) {
                    String s = ((String) status).trim().toUpperCase();
                    inferredSuccess = s.equals("SUCCESS") || s.equals("OK") || s.equals("COMPLETED");
                } else if (status instanceof Number) {
                    inferredSuccess = ((Number) status).intValue() >= 200 && ((Number) status).intValue() < 300;
                }
                resp.put("success", inferredSuccess);
            }

            return (resp != null) ? resp : java.util.Collections.emptyMap();

        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            // 7) Retry simple en cas 401/403 (token expiré)
            int code = ex.getRawStatusCode();
            String body = ex.getResponseBodyAsString();
            if (code == 401 || code == 403) {
                try {
                    log.warn("[BANK] tuition-payment HTTP {} → tentative relogin + retry", code);
                    if (ensureToken()) {
                        String retryJson = bankWebClient
                                .post()
                                .uri(uriBuilder -> uriBuilder.path(integrationTuitionPaymentEndpoint).build())
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                                .headers(h -> {
                                    if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                                        h.setBearerAuth(bankBearerToken);
                                    }
                                })
                                .bodyValue(new java.util.HashMap<String, Object>() {{
                                    put("parent_account_number", parentAccountNumber);
                                    put("establishment_id", establishmentId);
                                    put("student_id", studentId);
                                    put("amount", amount);
                                    put("academic_year", academicYear);
                                    put("period", period);
                                }})
                                .retrieve()
                                .bodyToMono(String.class)
                                .block();

                        if (retryJson == null || retryJson.isBlank()) return java.util.Collections.emptyMap();
                        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                        mapper.findAndRegisterModules();
                        @SuppressWarnings("unchecked")
                        java.util.Map<String, Object> resp = mapper.readValue(retryJson, java.util.Map.class);
                        if (resp != null && !resp.containsKey("success")) {
                            boolean inferredSuccess = false;
                            Object status = resp.get("status");
                            if (status instanceof String) {
                                String s = ((String) status).trim().toUpperCase();
                                inferredSuccess = s.equals("SUCCESS") || s.equals("OK") || s.equals("COMPLETED");
                            } else if (status instanceof Number) {
                                inferredSuccess = ((Number) status).intValue() >= 200 && ((Number) status).intValue() < 300;
                            }
                            resp.put("success", inferredSuccess);
                        }
                        return (resp != null) ? resp : java.util.Collections.emptyMap();
                    }
                } catch (Exception retryErr) {
                    log.error("[BANK] tuition-payment retry échoué: {}", retryErr.getMessage());
                }
            }
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("status", code);
            err.put("error", body);
            return err;

        } catch (Exception e) {
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("error", e.getMessage());
            return err;
        }
    }

    @Override
    public Map<String, Object> processScholarshipPayment(String establishmentId, String studentId, String month) {
        try {
            log.info("[BANK] POST {} (establishment_id={}, student_id={}, month={})",
                    integrationScholarshipPaymentEndpoint, establishmentId, studentId, month);

            // Auth si nécessaire
            ensureToken();

            var body = new java.util.HashMap<String, Object>();
            body.put("establishment_id", establishmentId);
            body.put("student_id", studentId);
            body.put("month", month);

            String json = bankWebClient
                    .post()
                    .uri(integrationScholarshipPaymentEndpoint)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> { if (bankBearerToken != null && !bankBearerToken.isBlank()) h.setBearerAuth(bankBearerToken); })
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (json == null || json.isBlank()) {
                return java.util.Map.of("success", false, "message", "Empty response");
            }

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules();
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> resp = mapper.readValue(json, java.util.Map.class);
            return (resp != null) ? resp : java.util.Collections.emptyMap();

        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("status", ex.getRawStatusCode());
            err.put("error", ex.getResponseBodyAsString());
            return err;
        } catch (Exception e) {
            var err = new java.util.HashMap<String, Object>();
            err.put("success", false);
            err.put("error", e.getMessage());
            return err;
        }
    }

    /**
     * Résout un ID de compte (PK) à partir d’un numéro de compte via l’API v1.
     * Suppose un endpoint de type: GET /v1/accounts/?account_number=XXXX
     * Retourne l'id (Long) du premier résultat si trouvé, sinon null.
     */
    private Long resolveAccountIdByNumberV1(String accountNumber) {
        try {
            String json = bankWebClient.get()
                    .uri(b -> b.path("/v1/accounts/").queryParam("account_number", accountNumber).build())
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .headers(h -> { if (bankBearerToken != null && !bankBearerToken.isBlank()) h.setBearerAuth(bankBearerToken); })
                    .retrieve().bodyToMono(String.class).block();
            if (json == null || json.isBlank()) return null;

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var root = mapper.readTree(json);
            var data = root.get("data");
            var arr = (data != null && data.isArray()) ? data : (data != null ? data.get("results") : null);
            if (arr == null || !arr.isArray() || arr.size() == 0) return null;

            var first = arr.get(0);
            if (first.hasNonNull("id")) return first.get("id").asLong();
            if (first.hasNonNull("account_id")) return first.get("account_id").asLong();
            return null;
        } catch (Exception e) {
            log.warn("resolveAccountIdByNumberV1({}) a échoué: {}", accountNumber, e.getMessage());
            return null;
        }
    }

    /**
     * Récupère un compte bancaire à partir de l’ID d’une personne.
     */
    @Override
    public AccountInfo getAccountByPersonId(Long personId) {
        try {
            log.info("[BANK] GET {} (personId={})", accountByPersonEndpoint, personId);

            return bankWebClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(accountByPersonEndpoint)
                            .build(personId))
                    .accept(org.springframework.http.MediaType.APPLICATION_JSON)
                    .exchangeToMono(resp -> {
                        if (resp.statusCode().value() == 404) {
                            log.debug("getAccountByPersonId() 404 pour personId={} (aucun compte lié).", personId);
                            return reactor.core.publisher.Mono.empty();
                        }
                        if (resp.statusCode().is2xxSuccessful()) {
                            return resp.bodyToMono(AccountInfo.class);
                        }
                        return resp.createException().flatMap(reactor.core.publisher.Mono::error);
                    })
                    .blockOptional()
                    .orElse(null);

        } catch (Exception e) {
            log.error("getAccountByPersonId() a échoué pour personId={}", personId, e);
            return null;
        }
    }
    /**
     * Récupère les infos d’un compte à partir de son ID.
     */
    @Override
    public AccountInfo getAccount(String accountId) {
        try {
            log.info("[BANK] GET {} (accountId={})", accountEndpoint, accountId);
            return bankWebClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(accountEndpoint)
                            .build(accountId))
                    .retrieve()
                    .bodyToMono(AccountInfo.class)
                    .block();
        } catch (Exception e) {
            log.error("getAccount() a échoué pour accountId={}", accountId, e);
            return null;
        }
    }

    private List<String> generateAlternateEmails(String original) {
        List<String> out = new ArrayList<>();
        try {
            int at = original.indexOf('@');
            if (at > 0) {
                String local = original.substring(0, at).toLowerCase().trim();
                String domain = original.substring(at).toLowerCase().trim();

                String noPunct = local.replaceAll("[+._-]", ""); // banque peut normaliser
                String uuid = java.util.UUID.randomUUID().toString().replace("-", "");
                String rand36 = Long.toString(Math.abs(new java.util.Random().nextLong()), 36);
                String nano = Long.toString(System.nanoTime(), 36);
                long millis = System.currentTimeMillis();

                // Variantes très distinctes même si ponctuation supprimée
                out.add(noPunct + nano + domain);                         // 1
                out.add(noPunct + rand36.substring(0, 8) + domain);       // 2
                out.add(noPunct + uuid.substring(0, 8) + domain);         // 3
                out.add(noPunct + millis + domain);                       // 4
                out.add(new StringBuilder(noPunct).reverse().toString()
                        + rand36.substring(0, 6) + domain);               // 5

                // Plus-addressing pour domaines type Gmail (si non filtré)
                out.add(local + "+" + nano + domain);                     // 6
                out.add(local + "+" + rand36.substring(0, 6) + domain);   // 7
                out.add(local + "+" + uuid.substring(0, 8) + domain);     // 8

                return out;
            }
        } catch (Exception ignored) {}
        // Fallback
        out.add(original + "." + System.currentTimeMillis());
        return out;
    }}
