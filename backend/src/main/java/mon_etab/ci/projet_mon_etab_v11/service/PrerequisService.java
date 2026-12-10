package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import org.springframework.stereotype.Service;

/**
 * Ordre de mise en service d'un établissement :
 * établissement → classes et matières → enseignants → élèves → cours.
 * Chaque méthode renvoie null si l'action est possible, sinon ce qu'il manque.
 */
@Service
@RequiredArgsConstructor
public class PrerequisService {

    private final ParametresService parametresService;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EnseignantRepository enseignantRepository;
    private final mon_etab.ci.projet_mon_etab_v11.repository.FiliereRepository filiereRepository;

    /** Ce qu'il manque, avec l'adresse où le régler. */
    public record Manque(String message, String lien) {}

    public Manque pourClassesEtMatieres() {
        if (!parametresService.identiteRenseignee()) {
            return new Manque("Renseignez d'abord l'établissement (nom, année scolaire) dans les paramètres.", "/dirigeant/parametres");
        }
        return null;
    }

    /** Classes : établissement renseigné, et au moins une filière si elles sont obligatoires. */
    public Manque pourClasses() {
        Manque m = pourClassesEtMatieres();
        if (m != null) return m;
        if (parametresService.filieresObligatoires() && filiereRepository.count() == 0) {
            return new Manque("Créez d'abord au moins une filière : chaque classe y est rattachée.", "/dirigeant/filieres/nouvelle");
        }
        return null;
    }

    public Manque pourEnseignants() {
        Manque m = pourClasses();
        if (m != null) return m;
        if (classeRepository.count() == 0) {
            return new Manque("Créez d'abord au moins une classe.", "/dirigeant/classes/nouvelle");
        }
        if (matiereRepository.count() == 0) {
            return new Manque("Créez d'abord au moins une matière.", "/dirigeant/matieres/nouvelle");
        }
        return null;
    }

    public Manque pourEleves() {
        Manque m = pourClasses();
        if (m != null) return m;
        if (classeRepository.count() == 0) {
            return new Manque("Créez d'abord au moins une classe pour y faire les inscriptions.", "/dirigeant/classes/nouvelle");
        }
        return null;
    }

    public Manque pourCours() {
        Manque m = pourEnseignants();
        if (m != null) return m;
        if (enseignantRepository.count() == 0) {
            return new Manque("Ajoutez d'abord au moins un enseignant.", "/dirigeant/enseignants/nouveau");
        }
        return null;
    }
}
