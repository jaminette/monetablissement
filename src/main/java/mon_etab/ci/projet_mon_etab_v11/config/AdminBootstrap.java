package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.Dirigeant;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.DirigeantRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Crée le compte dirigeant initial à partir de ADMIN_EMAIL / ADMIN_PASSWORD,
 * s'il n'existe pas encore. Permet de démarrer en production sans données de démo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements CommandLineRunner {

    private final DirigeantRepository dirigeantRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Override
    public void run(String... args) {
        if (!StringUtils.hasText(adminEmail) || !StringUtils.hasText(adminPassword)) {
            return;
        }
        if (dirigeantRepository.findByEmail(adminEmail).isPresent()) {
            return;
        }
        if (adminPassword.length() < 10) {
            log.warn("ADMIN_PASSWORD trop court (10 caractères minimum) : compte administrateur non créé");
            return;
        }
        dirigeantRepository.save(Dirigeant.builder()
                .nom("Admin")
                .prenom("Dirigeant")
                .email(adminEmail)
                .motDePasse(passwordEncoder.encode(adminPassword))
                .role(UserRole.ADMIN)
                .build());
        log.info("Compte administrateur initial créé : {}", adminEmail);
    }
}
