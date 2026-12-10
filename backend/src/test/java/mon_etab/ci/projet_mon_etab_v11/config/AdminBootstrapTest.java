package mon_etab.ci.projet_mon_etab_v11.config;

import mon_etab.ci.projet_mon_etab_v11.entity.Dirigeant;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.DirigeantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock DirigeantRepository repository;
    @Mock PasswordEncoder encoder;
    @InjectMocks AdminBootstrap bootstrap;

    private void configurer(String email, String password) {
        ReflectionTestUtils.setField(bootstrap, "adminEmail", email);
        ReflectionTestUtils.setField(bootstrap, "adminPassword", password);
    }

    @Test
    void neFaitRienSansConfiguration() {
        configurer("", "");
        bootstrap.run();
        verifyNoInteractions(repository);
    }

    @Test
    void creeLAdministrateurSIlNExistePas() {
        configurer("chef@etab.ci", "MotDePasseSolide1");
        when(repository.findByEmail("chef@etab.ci")).thenReturn(Optional.empty());
        when(encoder.encode("MotDePasseSolide1")).thenReturn("hash");

        bootstrap.run();

        ArgumentCaptor<Dirigeant> saved = ArgumentCaptor.forClass(Dirigeant.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("chef@etab.ci");
        assertThat(saved.getValue().getMotDePasse()).isEqualTo("hash");
        assertThat(saved.getValue().getRole()).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void neRecreePasUnAdministrateurExistant() {
        configurer("chef@etab.ci", "MotDePasseSolide1");
        when(repository.findByEmail("chef@etab.ci")).thenReturn(Optional.of(new Dirigeant()));
        bootstrap.run();
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnMotDePasseTropCourt() {
        configurer("chef@etab.ci", "123456");
        when(repository.findByEmail("chef@etab.ci")).thenReturn(Optional.empty());
        bootstrap.run();
        verify(repository, never()).save(any());
    }
}
