package mon_etab.ci.projet_mon_etab_v11.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.SecurityUtils;
import mon_etab.ci.projet_mon_etab_v11.dto.JWTTokenDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.LoginDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthenticateRessource {
    private final AuthenticationManager authenticationManager;

    @Value("${security.authentication.jwt.token-validity-in-seconds}")
    private long tokenValidityInSeconds;

    @Value("${security.authentication.jwt.token-validity-in-seconds-for-remember-me}")
    private long tokenValidityInSecondsForRememberMe;

    private final JwtEncoder jwtEncoder;


    private JWTTokenDTO createToken(Authentication authentication, Boolean rememberMe) {
        String authorities = authentication
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(" "));
        Instant now = Instant.now();
        Instant validity;
        validity = rememberMe? now.plus(this.tokenValidityInSecondsForRememberMe, ChronoUnit.SECONDS) :
                now.plus(this.tokenValidityInSeconds, ChronoUnit.SECONDS);

        JwtClaimsSet claimsSet = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(validity)
                .subject(authentication.getName())
                .claim(SecurityUtils.AUTHORITY_KEY, authorities)
                .build();
        JwsHeader jwsHeader = JwsHeader.with(SecurityUtils.JWT_ALGORITHM).build();
        return new JWTTokenDTO(this.jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, claimsSet)).getTokenValue());
    }



    /** Renvoie un jeton JWT. "/api/Authencicate/authentication" est conservé pour compatibilité. */
    @PostMapping({"/authenticate", "/Authencicate/authentication"})
    public ResponseEntity<JWTTokenDTO> authorize(@RequestBody LoginDTO loginDTO) {
        UsernamePasswordAuthenticationToken authenticationToken =
                new UsernamePasswordAuthenticationToken(loginDTO.getUsername(), loginDTO.getPassword());
        try {
            Authentication authentication = authenticationManager.authenticate(authenticationToken);
            return ResponseEntity.ok(createToken(authentication, loginDTO.isRememberMe()));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }

}