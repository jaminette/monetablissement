package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomUserDetailsService implements UserDetailsService {

    private final UtilisateurRepository utilisateurRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        log.debug("=== DEBUG UserDetailsService ===");
        log.debug("Recherche utilisateur avec email: " + email);
        
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.warn("ERREUR: Utilisateur non trouvé pour email: " + email);
                    return new UsernameNotFoundException("Utilisateur non trouvé : " + email);
                });

        log.debug("Utilisateur trouvé: " + utilisateur.getEmail());
        log.debug("Rôle: " + utilisateur.getRole());
        log.debug("Mot de passe hashé présent: " + (utilisateur.getMotDePasse() != null));
        
        // Personnel administratif désactivé : connexion refusée
        boolean actif = !(utilisateur instanceof mon_etab.ci.projet_mon_etab_v11.entity.Personnel p) || p.isActif();
        UserDetails userDetails = new User(
                utilisateur.getEmail(),
                utilisateur.getMotDePasse(),
                actif, true, true, true,
                getAuthorities(utilisateur)
        );
        
        log.debug("UserDetails créé avec authorities: " + userDetails.getAuthorities());
        log.debug("=== FIN DEBUG UserDetailsService ===");
        
        return userDetails;
    }

    private Collection<? extends GrantedAuthority> getAuthorities(Utilisateur utilisateur) {
        // Le rôle vient en premier (certaines pages lisent la première autorité), puis les domaines ouverts au personnel
        java.util.List<GrantedAuthority> autorites = new java.util.ArrayList<>();
        autorites.add(new SimpleGrantedAuthority("ROLE_" + utilisateur.getRole().name()));
        if (utilisateur instanceof mon_etab.ci.projet_mon_etab_v11.entity.Personnel p) {
            p.getModules().stream().sorted().forEach(m -> autorites.add(new SimpleGrantedAuthority(m.autorite())));
        }
        return autorites;
    }
}