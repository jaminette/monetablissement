package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/** Erreurs de l'API Angular : un message lisible, affiché tel quel par l'interface. */
@RestControllerAdvice(basePackages = "mon_etab.ci.projet_mon_etab_v11.web")
@Slf4j
public class ErreursWeb {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> integrite(DataIntegrityViolationException e) {
        String cause = String.valueOf(e.getMostSpecificCause().getMessage());
        log.warn("Refus d'intégrité : {}", cause);
        String c = cause.toLowerCase();
        String message;
        if (c.contains("foreign key") || c.contains("clé étrangère") || c.contains("referential")) {
            message = "Opération impossible : cet élément est encore utilisé ailleurs (cours, notes, inscriptions…).";
        } else if (c.contains("unique") || c.contains("duplicate") || c.contains("dupliqu")) {
            message = "Opération impossible : un enregistrement identique existe déjà.";
        } else if (c.contains("check")) {
            message = "La base de données a refusé une valeur. Redémarrez l'application pour mettre ses règles à jour, puis réessayez.";
        } else {
            message = "Opération impossible : la base de données a refusé l'enregistrement.";
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }

    /** Corps illisible (JSON invalide, valeur hors liste) : erreur de la requête, pas du serveur. */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> illisible(org.springframework.http.converter.HttpMessageNotReadableException e) {
        log.debug("Requête illisible : {}", e.getMessage());
        return ResponseEntity.badRequest().body(Map.of("message", "Données envoyées invalides."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> statut(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", e.getReason() != null ? e.getReason() : "Requête refusée."));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> refus(AccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Accès refusé."));
    }

    /** Règles métier des services (IllegalArgument/IllegalState, « introuvable »…). */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> metier(RuntimeException e) {
        boolean metier = e.getClass() == RuntimeException.class || e instanceof IllegalArgumentException || e instanceof IllegalStateException
                || e instanceof java.util.NoSuchElementException || e instanceof jakarta.persistence.EntityNotFoundException;
        if (!metier) {
            log.error("Erreur inattendue dans l'API web", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Une erreur inattendue est survenue."));
        }
        log.info("Refus métier : {}", e.getMessage());
        String m = e.getMessage() == null || e.getMessage().isBlank() ? "Opération impossible." : e.getMessage();
        return ResponseEntity.badRequest().body(Map.of("message", Character.toUpperCase(m.charAt(0)) + m.substring(1)));
    }
}
