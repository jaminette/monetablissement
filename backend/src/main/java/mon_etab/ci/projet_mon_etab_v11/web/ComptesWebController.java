package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.PersonnelService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/**
 * Espace Direction (chef d'établissement seulement) : nouveau mot de passe provisoire pour un parent,
 * un enseignant ou un élève qui a oublié le sien. Utile surtout quand l'envoi d'e-mails n'est pas configuré.
 * Le personnel administratif a son propre bouton dans « Personnel et accès ».
 */
@RestController
@RequestMapping("/web-api/direction/comptes")
@RequiredArgsConstructor
public class ComptesWebController {

    private static final Set<UserRole> CONCERNES = Set.of(UserRole.PARENT, UserRole.TEACHER, UserRole.STUDENT);

    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder passwordEncoder;
    private final JournalService journal;

    public record MotDePasseProvisoire(String nom, String email, String motDePasse) {}

    @PostMapping("/{id}/mot-de-passe")
    @Transactional
    public MotDePasseProvisoire reinitialiser(@PathVariable Long id) {
        Utilisateur u = utilisateurs.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable."));
        if (!CONCERNES.contains(u.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte ne se réinitialise pas ici.");
        }
        String mdp = PersonnelService.motDePasseProvisoire();
        u.setMotDePasse(passwordEncoder.encode(mdp));
        utilisateurs.save(u);
        String nom = u.getPrenom() + " " + u.getNom();
        journal.noter(DomaineJournal.COMPTES, "Mot de passe provisoire recréé",
                nom + " (" + u.getRole().getDisplayName() + ", " + u.getEmail() + ")");
        return new MotDePasseProvisoire(nom, u.getEmail(), mdp);
    }
}
