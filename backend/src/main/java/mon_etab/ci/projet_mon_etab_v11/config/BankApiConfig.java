package mon_etab.ci.projet_mon_etab_v11.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLEngine;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Configuration
public class BankApiConfig {

    @Value("${bank.api.base-url:http://localhost:8000}")
    private String baseUrl;

    @Value("${BANK_API_KEY:}")
    private String bankApiKey;

    @Value("${BANK_BEARER_TOKEN:}")
    private String bankBearerToken;

    @Value("${bank.api.connect-timeout:600s}")
    private Duration connectTimeout;

    @Value("${bank.api.read-timeout:600s}")
    private Duration readTimeout;

    // DEV ONLY: allow insecure TLS (self-signed / hostname mismatch)
    @Value("${bank.api.tls.insecure:false}")
    private boolean tlsInsecure;

    // Optional truststore configuration (recommended for PROD)
    @Value("${bank.tls.truststore:}")
    private String truststorePath;

    @Value("${bank.tls.truststorePassword:}")
    private String truststorePassword;

    @Value("${bank.tls.truststoreType:JKS}")
    private String truststoreType;

    @Bean
    public WebClient bankWebClient(WebClient.Builder builder) {
        HttpClient httpClient = HttpClient.create()
                .followRedirect(true)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, (int) connectTimeout.toMillis())
                .doOnConnected(conn -> {
                    conn.addHandlerLast(new ReadTimeoutHandler(readTimeout.toMillis(), TimeUnit.MILLISECONDS));
                    conn.addHandlerLast(new WriteTimeoutHandler(readTimeout.toMillis(), TimeUnit.MILLISECONDS));
                });

        if (baseUrl.startsWith("https")) {
            try {
                // 1) Preferred: load truststore if provided
                if (truststorePath != null && !truststorePath.isBlank()) {
                    Path tsPath = Paths.get(truststorePath);
                    KeyStore keyStore = KeyStore.getInstance(truststoreType);
                    try (InputStream is = Files.newInputStream(tsPath)) {
                        char[] pwd = (truststorePassword == null) ? null : truststorePassword.toCharArray();
                        keyStore.load(is, pwd);
                    }
                    TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                    tmf.init(keyStore);
                    SslContext ctx = SslContextBuilder.forClient()
                            .trustManager(tmf)
                            .build();
                    httpClient = httpClient.secure(sslSpec -> sslSpec.sslContext(ctx));
                }
                // 2) DEV fallback: insecure only if explicitly enabled
                else if (tlsInsecure) {
                    SslContext ctx = SslContextBuilder.forClient()
                            .trustManager(InsecureTrustManagerFactory.INSTANCE)
                            .build();
                    final SslContext finalCtx = ctx;
                    httpClient = httpClient.secure(sslSpec -> sslSpec
                            .sslContext(finalCtx)
                            .handlerConfigurator(sslHandler -> {
                                SSLEngine engine = sslHandler.engine();
                                SSLParameters params = engine.getSSLParameters();
                                // Disable hostname verification (DEV ONLY)
                                params.setEndpointIdentificationAlgorithm(null);
                                engine.setSSLParameters(params);
                            })
                    );
                }
                // 3) Else: default JVM truststore
            } catch (SSLException e) {
                // Fallback: leave default SSL if setup fails
            } catch (Exception e) {
                // Any other configuration error: keep default
            }
        }

        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(cfg -> cfg.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();

        WebClient.Builder b = builder
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .exchangeStrategies(strategies)
                .defaultHeader("Accept", "application/json");

        if (bankApiKey != null && !bankApiKey.isBlank()) {
            b = b.defaultHeader("X-API-Key", bankApiKey);
        }
        if (bankBearerToken != null && !bankBearerToken.isBlank()) {
            b = b.defaultHeader("Authorization", "Bearer " + bankBearerToken.trim());
        }

        return b.build();
    }
}
