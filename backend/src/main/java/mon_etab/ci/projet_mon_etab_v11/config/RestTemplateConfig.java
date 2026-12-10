package mon_etab.ci.projet_mon_etab_v11.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.io.FileInputStream;
import java.security.KeyStore;
import java.time.Duration;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

// HttpClient 5.x
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactoryBuilder;
import org.apache.hc.core5.ssl.SSLContexts;

@Configuration
public class RestTemplateConfig {

    @Value("${bank.api.base-url}")
    private String bankApiBaseUrl;

    @Value("${BANK_API_KEY:}")
    private String bankApiKey;

    @Value("${BANK_BEARER_TOKEN:}")
    private String bankBearerToken;

    // Chemin et mot de passe du truststore JKS contenant la chaîne du certificat de la banque
    // Exemple application.properties:
    // bank.ssl.trust-store=classpath:bank-truststore.jks (ou chemin absolu file:/...)
    // bank.ssl.trust-store-password=changeit
    @Value("${bank.ssl.trust-store:}")
    private String bankTrustStore;

    @Value("${bank.ssl.trust-store-password:}")
    private String bankTrustStorePassword;

    @Bean
    public RestTemplate restTemplate() {
        RestTemplate rt = new RestTemplate();
        HttpComponentsClientHttpRequestFactory rf = buildSslRequestFactoryIfConfigured();
        if (rf != null) {
            rt.setRequestFactory(rf);
        }
        return rt;
    }

    @Bean
    public RestTemplate bankRestTemplate(RestTemplateBuilder builder) {
        ClientHttpRequestInterceptor apiKeyInterceptor = (request, body, execution) -> {
            if (bankApiKey != null && !bankApiKey.isBlank()) {
                request.getHeaders().add("X-API-Key", bankApiKey);
            }
            if (bankBearerToken != null && !bankBearerToken.isBlank()) {
                request.getHeaders().add("Authorization", "Bearer " + bankBearerToken.trim());
            }
            return execution.execute(request, body);
        };

        RestTemplate rt = builder
                .rootUri(bankApiBaseUrl)
                .setConnectTimeout(Duration.ofSeconds(10))
                .setReadTimeout(Duration.ofSeconds(30))
                .additionalInterceptors(apiKeyInterceptor)
                .build();

        HttpComponentsClientHttpRequestFactory rf = buildSslRequestFactoryIfConfigured();
        if (rf != null) {
            rt.setRequestFactory(rf);
        }
        return rt;
    }

    private HttpComponentsClientHttpRequestFactory buildSslRequestFactoryIfConfigured() {
        try {
            if (bankTrustStore == null || bankTrustStore.isBlank()) {
                return null; // pas de config SSL spécifique
            }

            SSLContext sslContext;
            String path = bankTrustStore;
            if (path.startsWith("classpath:")) {
                try (var is = this.getClass().getResourceAsStream("/" + path.substring("classpath:".length()))) {
                    if (is == null) return null;
                    KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
                    ks.load(is, bankTrustStorePassword != null ? bankTrustStorePassword.toCharArray() : null);
                    TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                    tmf.init(ks);
                    sslContext = SSLContexts.custom().loadTrustMaterial(ks, null).build();
                }
            } else {
                try (FileInputStream fis = new FileInputStream(path.replace("file:", ""))) {
                    KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
                    ks.load(fis, bankTrustStorePassword != null ? bankTrustStorePassword.toCharArray() : null);
                    TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                    tmf.init(ks);
                    sslContext = SSLContexts.custom().loadTrustMaterial(ks, null).build();
                }
            }

            SSLConnectionSocketFactory sslSocketFactory = SSLConnectionSocketFactoryBuilder.create()
                    .setSslContext(sslContext)
                    .build();

            var connManager = PoolingHttpClientConnectionManagerBuilder.create()
                    .setSSLSocketFactory(sslSocketFactory)
                    .build();

            CloseableHttpClient httpClient = HttpClients.custom()
                    .setConnectionManager(connManager)
                    .build();

            return new HttpComponentsClientHttpRequestFactory(httpClient);
        } catch (Exception e) {
            return null; // fallback défaut
        }
    }
}
