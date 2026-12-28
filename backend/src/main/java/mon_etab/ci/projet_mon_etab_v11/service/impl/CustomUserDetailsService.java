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
    private final mon_etab.ci.projet_mon_etab_v11.repository.EtablissementRepository etablissementRepository;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement execution;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // Le compte peut appartenir à n'importe quel établissement : recherche au niveau de la plateforme
        return execution.enPlateforme(() -> charger(email));
    }

    private UserDetails charger(String email) {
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
        // Établissement suspendu par la plateforme : compte verrouillé
        boolean etablissementOuvert = utilisateur.getRole() == mon_etab.ci.projet_mon_etab_v11.enums.UserRole.SUPER_ADMIN
                || etablissementRepository.findById(utilisateur.getEtablissementId() == null ? -1L : utilisateur.getEtablissementId())
                        .map(mon_etab.ci.projet_mon_etab_v11.entity.Etablissement::isActif).orElse(false);
        UserDetails userDetails = new User(
                utilisateur.getEmail(),
                utilisateur.getMotDePasse(),
                actif, true, true, etablissementOuvert,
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