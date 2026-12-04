package mon_etab.ci.projet_mon_etab_v11.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${app.cors.allowed-origins:*}")
    private String[] allowedOrigins;

    @Value("${app.cors.allowed-methods:GET,POST,PUT,DELETE,OPTIONS}")
    private String[] allowedMethods;

    @Value("${app.cors.allowed-headers:Authorization,Content-Type}")
    private String[] allowedHeaders;

    @Value("${app.cors.allow-credentials:true}")
    private boolean allowCredentials;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = flatten(allowedOrigins);
        String[] methods = flatten(allowedMethods);
        String[] headers = flatten(allowedHeaders);

        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods(methods)
                .allowedHeaders(headers)
                .allowCredentials(allowCredentials);
    }

    private String[] flatten(String[] in) {
        if (in == null || in.length == 0) return new String[]{"*"};
        if (in.length == 1 && in[0] != null && in[0].contains(",")) {
            return Arrays.stream(in[0].split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toArray(String[]::new);
        }
        return Arrays.stream(in)
                .map(s -> s == null ? "" : s.trim())
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
    }
}
