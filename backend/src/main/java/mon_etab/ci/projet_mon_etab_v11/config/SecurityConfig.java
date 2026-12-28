package mon_etab.ci.projet_mon_etab_v11.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Deux chaînes de sécurité distinctes :
 * <ul>
 *   <li><b>/api/**</b> : API REST sans état, authentification par jeton JWT (Bearer).
 *       Pas de session, donc pas de CSRF.</li>
 *   <li><b>Tout le reste</b> : application web Thymeleaf, connexion par formulaire et session,
 *       protection CSRF active.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true)
public class SecurityConfig {

    /** Routes publiques de l'API (obtention d'un jeton). */
    private static final String[] PUBLIC_API = {
            "/api/authenticate",
            "/api/Authencicate/authentication",
            "/api/auth/login",
            "/api/auth/login-jwt",
            "/api/paydunya/notification", // notification de PayDunya, contrôlée par empreinte (voir PaydunyaNotificationController)
    };

    private static final String[] PUBLIC_WEB = {
            "/", "/presentation", "/app", "/app/**", "/web-api/session", "/web-api/session/code", "/web-api/session/etablissement", "/e/**", "/photos/logos/**", "/login", "/mot-de-passe-oublie", "/reinitialiser", "/css/**", "/js/**", "/images/**", "/videos/**", "/static/**", "/favicon.ico", "/error",
            "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/webjars/**",
            "/actuator/health", "/actuator/health/**", "/actuator/info",
    };

    @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:5173}")
    private String allowedOrigins;

    @Value("${app.cors.allowed-methods:GET,POST,PUT,DELETE,OPTIONS}")
    private String allowedMethods;

    @Value("${app.cors.allowed-headers:Authorization,Content-Type}")
    private String allowedHeaders;

    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**")
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(authz -> authz
                .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
                .requestMatchers(PUBLIC_API).permitAll()
                .requestMatchers("/api/utilisateurs/**", "/api/dirigeants/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
            .addFilterAfter(new mon_etab.ci.projet_mon_etab_v11.config.etablissement.CloisonPlateforme(jdbcCloison),
                    org.springframework.security.web.access.intercept.AuthorizationFilter.class);
        return http.build();
    }

    @org.springframework.beans.factory.annotation.Autowired
    private mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository utilisateurRepositoryDoubleAuth;
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.DoubleAuthService doubleAuthService;
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private mon_etab.ci.projet_mon_etab_v11.service.JournalService journalServiceDoubleAuth;

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcCloison;

    @Bean
    @Order(2)
    public SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authz -> authz
                .requestMatchers(PUBLIC_WEB).permitAll()
                // Back-office de la plateforme (tous les établissements)
                .requestMatchers("/web-api/plateforme/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/eleve/**").hasAnyRole("STUDENT", "ADMIN")
                .requestMatchers("/enseignant/**").hasAnyRole("TEACHER", "ADMIN")
                .requestMatchers("/parent/**").hasAnyRole("PARENT", "ADMIN")
                // Personnel administratif : seulement les domaines qui lui sont ouverts ; paramètres et personnel réservés à la direction
                .requestMatchers("/dirigeant/parametres/**", "/dirigeant/personnel/**").hasRole("ADMIN")
                .requestMatchers("/dirigeant/profil/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers(cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces.PILOTAGE)).hasAnyAuthority("ROLE_ADMIN", "MODULE_PILOTAGE")
                .requestMatchers(cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces.ELEVES)).hasAnyAuthority("ROLE_ADMIN", "MODULE_ELEVES")
                .requestMatchers(cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces.VIE_SCOLAIRE)).hasAnyAuthority("ROLE_ADMIN", "MODULE_VIE_SCOLAIRE")
                .requestMatchers(cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces.FINANCES)).hasAnyAuthority("ROLE_ADMIN", "MODULE_FINANCES")
                .requestMatchers(cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces.PERSONNEL)).hasAnyAuthority("ROLE_ADMIN", "MODULE_PERSONNEL")
                .requestMatchers(cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces.PEDAGOGIE)).hasAnyAuthority("ROLE_ADMIN", "MODULE_PEDAGOGIE")
                .requestMatchers("/dirigeant/**").hasRole("ADMIN")
                // API de l'application Angular (session du navigateur, mêmes droits que les pages)
                .requestMatchers("/web-api/enseignant/**").hasRole("TEACHER")
                .requestMatchers("/web-api/parent/**").hasRole("PARENT")
                .requestMatchers("/web-api/eleve/**").hasRole("STUDENT")
                .requestMatchers("/web-api/direction/journal/**").hasRole("ADMIN")
                .requestMatchers("/web-api/direction/tableau-de-bord", "/web-api/direction/statistiques").hasAnyAuthority("ROLE_ADMIN", "MODULE_PILOTAGE")
                .requestMatchers(HttpMethod.GET, "/web-api/direction/classes/**").hasAnyAuthority("ROLE_ADMIN", "MODULE_ELEVES", "MODULE_PEDAGOGIE")
                // Liste des élèves : élèves ou pédagogie ; fiche, inscription et modification : élèves seulement
                .requestMatchers(HttpMethod.GET, "/web-api/direction/eleves").hasAnyAuthority("ROLE_ADMIN", "MODULE_ELEVES", "MODULE_PEDAGOGIE")
                .requestMatchers("/web-api/direction/eleves/**").hasAnyAuthority("ROLE_ADMIN", "MODULE_ELEVES")
                .requestMatchers("/web-api/direction/classes/**", "/web-api/direction/matieres/**", "/web-api/direction/filieres/**", "/web-api/direction/cours/**",
                        "/web-api/direction/bulletins/**", "/web-api/direction/bareme/**", "/web-api/direction/ues/**", "/web-api/direction/annees/**",
                        "/web-api/direction/conseil/**")
                    .hasAnyAuthority("ROLE_ADMIN", "MODULE_PEDAGOGIE")
                .requestMatchers("/web-api/direction/enseignants/**", "/web-api/direction/vacations/**").hasAnyAuthority("ROLE_ADMIN", "MODULE_PERSONNEL")
                .requestMatchers("/web-api/direction/discipline/**", "/web-api/direction/cahier/**").hasAnyAuthority("ROLE_ADMIN", "MODULE_VIE_SCOLAIRE")
                .requestMatchers("/web-api/direction/parents/**", "/web-api/direction/inscriptions/**").hasAnyAuthority("ROLE_ADMIN", "MODULE_ELEVES")
                .requestMatchers("/web-api/direction/scolarite/**").hasAnyAuthority("ROLE_ADMIN", "MODULE_FINANCES")
                .requestMatchers("/web-api/direction/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                // Code demandé ensuite si la double authentification est active
                .successHandler(DoubleAuthConfig.apresMotDePasse(utilisateurRepositoryDoubleAuth, doubleAuthService, journalServiceDoubleAuth))
                .permitAll()
            )
            .addFilterAfter(DoubleAuthConfig.filtre(), org.springframework.security.web.access.ExceptionTranslationFilter.class)
            .addFilterAfter(new mon_etab.ci.projet_mon_etab_v11.config.etablissement.CloisonPlateforme(jdbcCloison),
                    org.springframework.security.web.access.intercept.AuthorizationFilter.class)
            // L'application Angular reçoit un 401 (et non la page de connexion) quand la session manque
            .exceptionHandling(e -> e.authenticationEntryPoint(entreeWeb()))
            .logout(logout -> logout
                // Certaines pages utilisent un simple lien <a href="/logout"> : on accepte GET et POST.
                .logoutRequestMatcher(new OrRequestMatcher(
                        new AntPathRequestMatcher("/logout", "GET"),
                        new AntPathRequestMatcher("/logout", "POST")))
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            );
        return http.build();
    }

    /** Lit les rôles depuis la revendication "auth" du jeton (ex. "ROLE_ADMIN"). */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthorityPrefix("");
        authorities.setAuthoritiesClaimName(SecurityUtils.AUTHORITY_KEY);
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(split(allowedOrigins));
        configuration.setAllowedMethods(split(allowedMethods));
        configuration.setAllowedHeaders(split(allowedHeaders));
        // API sans état par jeton Bearer : aucun cookie à transmettre.
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Pages : renvoi vers /login ; API de l'application Angular : 401, qu'elle traite elle-même. */
    private static org.springframework.security.web.AuthenticationEntryPoint entreeWeb() {
        var cas = new java.util.LinkedHashMap<org.springframework.security.web.util.matcher.RequestMatcher, org.springframework.security.web.AuthenticationEntryPoint>();
        cas.put(new AntPathRequestMatcher("/web-api/**"),
                new org.springframework.security.web.authentication.HttpStatusEntryPoint(org.springframework.http.HttpStatus.UNAUTHORIZED));
        var entree = new org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint(cas);
        entree.setDefaultEntryPoint(new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login"));
        return entree;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }


    private static List<String> split(String csv) {
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String[] cheminsDuModule(mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces m) {
        return m.getChemins().toArray(String[]::new);
    }
}
