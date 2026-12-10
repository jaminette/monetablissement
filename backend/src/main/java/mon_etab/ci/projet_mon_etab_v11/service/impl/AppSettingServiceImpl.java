package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.BankAccountDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.BankDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.LoginBankDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.TokenBankDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.AccountTypeDTO;
import mon_etab.ci.projet_mon_etab_v11.recordsDTO.AccountTypePageDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AppSettingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Arrays;
import java.util.List;
import java.util.Collections;

@Service
@Slf4j
public class AppSettingServiceImpl implements AppSettingService {

    private final WebClient bankWebClient;

    // ⚙️ URL de base de l'API bancaire externe (configurable dans application.properties)
    @Value("${bank.api.base-url}")
    private String bankApiBaseUrl;


    @Value("${bank.cache.account-types-ttl-seconds:25920000}") // 30 jours par défaut
    private long accountTypesTtlSeconds;
    private volatile java.util.List<AccountTypeDTO> cachedPublicAccountTypes;
    private volatile java.time.Instant cachedPublicAccountTypesAt;


    public AppSettingServiceImpl(WebClient bankWebClient) {

        this.bankWebClient = bankWebClient;
    }

    /**
     * ⚠️ Méthode placeholder sans paramètre (peut rester vide ou appeler la version complète pour des tests)
     */
    @Override
    public void openBankAccount() {
        log.warn("⚠️ Appel de openBankAccount() sans paramètres - placeholder uniquement.");
    }

    /**
     * ✅ Authentification auprès de la banque externe (WebClient)
     */
    @Override
    public TokenBankDTO loginBankAccount(LoginBankDTO loginRequest) {
        String url = bankApiBaseUrl + "/auth/login";
        try {
            TokenBankDTO token = bankWebClient
                    .post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(loginRequest)
                    .retrieve()
                    .bodyToMono(TokenBankDTO.class)
                    .block();
            log.info("✅ Authentification réussie pour {}", loginRequest.email());
            return token;
        } catch (Exception e) {
            log.error("❌ Erreur d’authentification : {}", e.getMessage());
            throw new RuntimeException("Erreur d’authentification auprès de la banque", e);
        }
    }

    /**
     * ✅ Récupère la liste des banques disponibles (optionnel: déjà implémenté ailleurs via WebClient)
     */
    @Override
    public List<BankDTO> getBanks(String accessToken) {
        String url = bankApiBaseUrl + "/banks";
        try {
            BankDTO[] arr = bankWebClient
                    .get()
                    .uri(url)
                    .headers(h -> { if (accessToken != null && !accessToken.isBlank()) h.setBearerAuth(accessToken); })
                    .retrieve()
                    .bodyToMono(BankDTO[].class)
                    .block();
            int count = arr != null ? arr.length : 0;
            log.info("✅ {} banques récupérées depuis l’API (WebClient)", count);
            return arr != null ? Arrays.asList(arr) : Collections.emptyList();
        } catch (Exception e) {
            log.error("❌ Erreur récupération banques : {}", e.getMessage());
            throw new RuntimeException("Impossible de récupérer la liste des banques", e);
        }
    }

    /**
     * ✅ Vérifie si un compte bancaire existe pour un email donné (WebClient)
     */
    @Override
    public boolean checkExistingBankAccount(String accessToken, String email) {
        String url = bankApiBaseUrl + "/accounts/check?email=" + email;
        try {
            Boolean exists = bankWebClient
                    .get()
                    .uri(url)
                    .headers(h -> { if (accessToken != null && !accessToken.isBlank()) h.setBearerAuth(accessToken); })
                    .retrieve()
                    .bodyToMono(Boolean.class)
                    .onErrorResume(ex -> {
                        log.error("❌ Erreur vérification compte: {}", ex.getMessage());
                        return Mono.just(false);
                    })
                    .block();
            boolean res = Boolean.TRUE.equals(exists);
            log.info("🔍 Vérification compte [{}] : {}", email, res ? "existe ✅" : "n’existe pas ❌");
            return res;
        } catch (Exception e) {
            log.error("❌ Erreur vérification compte: {}", e.getMessage());
            throw new RuntimeException("Erreur lors de la vérification du compte bancaire", e);
        }
    }

    /**
     * ✅ Ouvre un compte bancaire (version complète avec DTO + token) via WebClient
     */
    @Override
    public BankAccountDTO openBankAccount(BankAccountDTO request, String accessToken) {
        String url = bankApiBaseUrl + "/accounts";
        try {
            BankAccountDTO resp = bankWebClient
                    .post()
                    .uri(url)
                    .headers(h -> { if (accessToken != null && !accessToken.isBlank()) h.setBearerAuth(accessToken); })
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(BankAccountDTO.class)
                    .block();
            log.info("✅ Compte bancaire créé pour {}", request.email());
            return resp;
        } catch (Exception e) {
            log.error("❌ Erreur création compte bancaire : {}", e.getMessage());
            throw new RuntimeException("Erreur lors de la création du compte bancaire", e);
        }
    }

    /**
     * ✅ Récupère la liste des types de compte (API sécurisée) via WebClient
     */
    @Override
    public List<AccountTypeDTO> getAccountTypes(String accessToken) {
        String url = bankApiBaseUrl + "/v1/account-types/";
        try {
            AccountTypePageDTO page = bankWebClient
                    .get()
                    .uri(url)
                    .headers(h -> { if (accessToken != null && !accessToken.isBlank()) h.setBearerAuth(accessToken); })
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .bodyToMono(AccountTypePageDTO.class)
                    .block();
            List<AccountTypeDTO> results = page != null ? page.results() : null;
            int count = results != null ? results.size() : 0;
            log.info("✅ {} types de compte récupérés (sécurisé/WebClient)", count);
            return results != null ? results : Collections.emptyList();
        } catch (Exception e) {
            log.error("❌ Erreur getAccountTypes (WebClient) : {}", e.getMessage());
            throw new RuntimeException("Impossible de récupérer les types de compte (sécurisé)", e);
        }
    }

    /**
     * ✅ Récupère la liste des types de compte (API publique) via WebClient
     */
//    @Override
//    public List<AccountTypeDTO> getPublicAccountTypes() {
//        String url = bankApiBaseUrl + "/public/account-types/";
//        try {
//            AccountTypePageDTO page = bankWebClient
//                    .get()
//                    .uri(url)
//                    .accept(MediaType.APPLICATION_JSON)
//                    .retrieve()
//                    .bodyToMono(AccountTypePageDTO.class)
//                    .block();
//            List<AccountTypeDTO> results = page != null ? page.results() : null;
//            log.info("✅ {} types de compte récupérés (public/WebClient)", results != null ? results.size() : 0);
//            return results != null ? results : Collections.emptyList();
//        } catch (Exception e) {
//            log.error("❌ Erreur getPublicAccountTypes (WebClient): {}", e.getMessage());
//            throw new RuntimeException("Erreur lors de l'appel de l'API publique account-types", e);
//        }
//    }

    @Override
    public List<AccountTypeDTO> getPublicAccountTypes() {
        String url = bankApiBaseUrl + "/public/account-types/";
        // 1) Cache frais → retour immédiat
        if (cachedPublicAccountTypes != null && cachedPublicAccountTypesAt != null) {
            var age = java.time.Duration.between(cachedPublicAccountTypesAt, java.time.Instant.now());
            if (age.compareTo(java.time.Duration.ofSeconds(accountTypesTtlSeconds)) < 0) {
                log.debug("📦 account-types (public) depuis cache, âge={}s", age.toSeconds());
                return cachedPublicAccountTypes;
            }
        }

        int maxAttempts = 3;
        int attempt = 0;
        long defaultBackoffMs = 1000L;

        while (attempt < maxAttempts) {
            attempt++;
            try {
                AccountTypePageDTO page = bankWebClient
                        .get()
                        .uri(url)
                        .accept(MediaType.APPLICATION_JSON)
                        .exchangeToMono(resp -> {
                            if (resp.statusCode().value() == 429) {
                                String retryAfter = resp.headers().asHttpHeaders().getFirst("Retry-After");
                                return Mono.error(new TooManyRequestsException(retryAfter));
                            }
                            return resp.bodyToMono(AccountTypePageDTO.class);
                        })
                        .block();

                java.util.List<AccountTypeDTO> results = (page != null && page.results() != null)
                        ? page.results()
                        : java.util.Collections.emptyList();

                // Mise en cache
                this.cachedPublicAccountTypes = results;
                this.cachedPublicAccountTypesAt = java.time.Instant.now();

                log.info("✅ {} types de compte récupérés (public/WebClient)", results.size());
                return results;
            } catch (TooManyRequestsException tre) {
                long delayMs = parseRetryAfterToMillis(tre.getRetryAfter(), defaultBackoffMs * attempt);
                log.warn("⏳ 429 Too Many Requests sur {} — tentative {}/{} — attente {} ms avant retry", url, attempt, maxAttempts, delayMs);
                safeSleep(delayMs);
            } catch (Exception e) {
                log.error("❌ Erreur getPublicAccountTypes (WebClient): {}", e.getMessage());
                break; // autre erreur: on arrête
            }
        }

        // Fallback: cache (stale) si dispo, sinon vide
        if (cachedPublicAccountTypes != null) {
            log.info("↩️ Fallback: account-types depuis cache (stale)");
            return cachedPublicAccountTypes;
        }
        log.warn("↩️ Fallback: aucune donnée en cache, retour liste vide");
        return java.util.Collections.emptyList();
    }

    private static long parseRetryAfterToMillis(String retryAfterHeader, long defaultMs) {
        if (retryAfterHeader == null || retryAfterHeader.isBlank()) return defaultMs;
        try {
            long seconds = java.lang.Long.parseLong(retryAfterHeader.trim());
            return Math.max(0, seconds * 1000L);
        } catch (NumberFormatException nfe) {
            try {
                java.time.ZonedDateTime date = java.time.ZonedDateTime.parse(
                        retryAfterHeader,
                        java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME
                );
                long ms = java.time.Duration.between(java.time.Instant.now(), date.toInstant()).toMillis();
                return Math.max(0, ms);
            } catch (Exception ignored) {
                return defaultMs;
            }
        }
    }

    private static void safeSleep(long ms) {
        try {
            if (ms > 0) Thread.sleep(ms);
        } catch (InterruptedException ie) {
            java.lang.Thread.currentThread().interrupt();
        }
    }

    private static class TooManyRequestsException extends RuntimeException {
        private final String retryAfter;
        public TooManyRequestsException(String retryAfter) { this.retryAfter = retryAfter; }
        public String getRetryAfter() { return retryAfter; }
    }
}
