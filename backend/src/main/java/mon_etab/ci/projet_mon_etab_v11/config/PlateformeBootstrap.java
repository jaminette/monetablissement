package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.AdministrateurPlateforme;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.AdministrateurPlateformeRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Crée le compte administrateur de la plateforme (back-office des établissements) à partir de
 * PLATEFORME_EMAIL / PLATEFORME_PASSWORD, s'il n'existe pas encore.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlateformeBootstrap implements CommandLineRunner {

    private final AdministrateurPlateformeRepository administrateurs;
    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder passwordEncoder;
    private final ExecutionEtablissement execution;

    @Value("${app.plateforme.email:}")
    private String email;

    @Value("${app.plateforme.password:}")
    private String motDePasse;

    @Override
    public void run(String... args) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(motDePasse)) {
            return;
        }
        if (motDePasse.length() < 12) {
            log.warn("PLATEFORME_PASSWORD trop court (12 caractères minimum) : compte plateforme non créé");
            return;
        }
        execution.enPlateforme(() -> {
            if (utilisateurs.findByEmail(email).isPresent()) {
                return null;
            }
            administrateurs.save(AdministrateurPlateforme.builder()
                    .nom("")
                    .prenom("Administrateur plateforme")
                    .email(email)
                    .motDePasse(passwordEncoder.encode(motDePasse))
                    .role(UserRole.SUPER_ADMIN)
                    .build());
            log.info("Compte administrateur de la plateforme créé : {}", email);
            return null;
        });
    }
}
