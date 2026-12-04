package mon_etab.ci.projet_mon_etab_v11.service.impl;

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
public class CustomUserDetailsService implements UserDetailsService {

    private final UtilisateurRepository utilisateurRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        System.out.println("=== DEBUG UserDetailsService ===");
        System.out.println("Recherche utilisateur avec email: " + email);
        
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> {
                    System.err.println("ERREUR: Utilisateur non trouvé pour email: " + email);
                    return new UsernameNotFoundException("Utilisateur non trouvé : " + email);
                });

        System.out.println("Utilisateur trouvé: " + utilisateur.getEmail());
        System.out.println("Rôle: " + utilisateur.getRole());
        System.out.println("Mot de passe hashé présent: " + (utilisateur.getMotDePasse() != null));
        
        UserDetails userDetails = new User(
                utilisateur.getEmail(),
                utilisateur.getMotDePasse(),
                getAuthorities(utilisateur)
        );
        
        System.out.println("UserDetails créé avec authorities: " + userDetails.getAuthorities());
        System.out.println("=== FIN DEBUG UserDetailsService ===");
        
        return userDetails;
    }

    private Collection<? extends GrantedAuthority> getAuthorities(Utilisateur utilisateur) {
        String roleName = "ROLE_" + utilisateur.getRole().name();
        return Collections.singletonList(new SimpleGrantedAuthority(roleName));
    }
}