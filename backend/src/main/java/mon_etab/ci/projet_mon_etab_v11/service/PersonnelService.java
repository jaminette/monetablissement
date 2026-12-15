package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Personnel;
import mon_etab.ci.projet_mon_etab_v11.enums.FonctionPersonnel;
import mon_etab.ci.projet_mon_etab_v11.enums.ModuleAcces;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.PersonnelRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.*;

/** Personnel administratif : comptes, fonctions et domaines ouverts dans l'espace Direction. */
@Service
@RequiredArgsConstructor
public class PersonnelService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom HASARD = new SecureRandom();

    private final PersonnelRepository repository;
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    /** Compte créé, avec le mot de passe provisoire à transmettre (affiché une seule fois). */
    public record Creation(Personnel personnel, String motDePasse) {}

    @Transactional(readOnly = true)
    public List<Personnel> tous() {
        return repository.findAllByOrderByNomAscPrenomAsc();
    }

    @Transactional
    public Creation creer(String prenom, String nom, String email, String telephone, FonctionPersonnel fonction, Set<ModuleAcces> modules) {
        if (prenom == null || prenom.isBlank() || nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Le prénom et le nom sont obligatoires.");
        }
        String mail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Adresse e-mail invalide.");
        }
        if (utilisateurRepository.findByEmail(mail).isPresent()) {
            throw new IllegalArgumentException("Un compte existe déjà avec l'adresse " + mail + ".");
        }
        String mdp = motDePasseProvisoire();
        FonctionPersonnel f = fonction != null ? fonction : FonctionPersonnel.AUTRE;
        Personnel p = Personnel.builder().prenom(prenom.trim()).nom(nom.trim()).email(mail)
                .telephone(telephone == null || telephone.isBlank() ? null : telephone.trim())
                .role(UserRole.STAFF).motDePasse(passwordEncoder.encode(mdp)).fonction(f)
                .modules(copie(modules != null ? modules : f.getModulesParDefaut())).actif(true).build();
        return new Creation(repository.save(p), mdp);
    }

    /** Fonction et domaines ; pris en compte à la prochaine connexion de la personne. */
    @Transactional
    public void modifier(Long id, FonctionPersonnel fonction, Set<ModuleAcces> modules, boolean actif) {
        Personnel p = parId(id);
        if (fonction != null) {
            p.setFonction(fonction);
        }
        p.setModules(copie(modules));
        p.setActif(actif);
        repository.save(p);
    }

    @Transactional
    public String reinitialiser(Long id) {
        Personnel p = parId(id);
        String mdp = motDePasseProvisoire();
        p.setMotDePasse(passwordEncoder.encode(mdp));
        repository.save(p);
        return mdp;
    }

    private Personnel parId(Long id) {
        return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Membre du personnel introuvable."));
    }

    private static Set<ModuleAcces> copie(Set<ModuleAcces> m) {
        return m == null || m.isEmpty() ? EnumSet.noneOf(ModuleAcces.class) : EnumSet.copyOf(m);
    }

    public static String motDePasseProvisoire() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            b.append(ALPHABET.charAt(HASARD.nextInt(ALPHABET.length())));
        }
        return b.toString();
    }
}
