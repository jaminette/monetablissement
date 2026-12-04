package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.AuthResponse;
import mon_etab.ci.projet_mon_etab_v11.dto.LoginRequest;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AuthController {

    private final UtilisateurRepository utilisateurRepository;
    private final AuthenticationManagerBuilder authenticationManagerBuilder;
    private final AuthenticationManager authenticationManager;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> authenticateUser(@RequestBody LoginRequest loginRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    loginRequest.getEmail(),
                    loginRequest.getMotDePasse()
            )
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);

            // Récupérer l'utilisateur authentifié
            Utilisateur utilisateur = utilisateurRepository.findByEmail(loginRequest.getEmail())
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));

            // Pas besoin de JWT - utilisation des sessions
            AuthResponse authResponse = AuthResponse.builder()
                .userId(utilisateur.getId())
                .email(utilisateur.getEmail())
                .nom(utilisateur.getNom())
                .prenom(utilisateur.getPrenom())
                .role(utilisateur.getRole())
                .message("Connexion réussie")
                .build();

            return ResponseEntity.ok(authResponse);
        } catch (Exception e) {
            AuthResponse errorResponse = AuthResponse.builder()
                .message("Email ou mot de passe incorrect")
                .build();
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    @PostMapping("/login-jwt")
    public ResponseEntity<AuthResponse> loginJwt(@RequestBody LoginRequest loginRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    loginRequest.getEmail(),
                    loginRequest.getMotDePasse()
                )
            );

            UserDetails userDetails = (UserDetails) authentication.getPrincipal();

            AuthResponse response = AuthResponse.builder()
                .email(userDetails.getUsername())
                .message("Connexion réussie")
                .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            AuthResponse response = AuthResponse.builder()
                .message("Identifiants invalides")
                .build();
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/validate")
    public ResponseEntity<AuthResponse> validateToken(@RequestHeader("Authorization") String authHeader) {
        try {
            AuthResponse response = AuthResponse.builder()
                .message("Cette fonctionnalité n'est plus disponible")
                .build();
            return ResponseEntity.badRequest().body(response);
            
        } catch (Exception e) {
            AuthResponse response = AuthResponse.builder()
                .message("Erreur de validation du token")
                .build();
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout() {
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok("Déconnexion réussie");
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }

        String email = authentication.getName();
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));

        AuthResponse response = AuthResponse.builder()
            .userId(utilisateur.getId())
            .email(utilisateur.getEmail())
            .nom(utilisateur.getNom())
            .prenom(utilisateur.getPrenom())
            .role(utilisateur.getRole())
            .build();

        return ResponseEntity.ok(response);
    }
}