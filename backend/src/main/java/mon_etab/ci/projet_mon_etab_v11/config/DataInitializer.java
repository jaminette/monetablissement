package mon_etab.ci.projet_mon_etab_v11.config;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.enums.GradeType;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Jeu de données de démonstration (comptes avec mot de passe "123456").
 * Actif uniquement si app.demo-data.enabled=true : ne jamais l'activer en production.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UtilisateurRepository utilisateurRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final ParentRepository parentRepository;
    private final DirigeantRepository dirigeantRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final NoteRepository noteRepository;
    private final AbsenceRepository absenceRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) throws Exception {
        // Afficher un résumé des données existantes mais NE PAS quitter pour permettre l'idempotence
        long usersCount = utilisateurRepository.count();
        log.info("=== INITIALISATION DES DONNÉES (mode idempotent) ===");
        log.info("Utilisateurs existants : " + usersCount);

        // Classes (get or create)
        Classe sixiemeA = getOrCreateClasse("6ème A");
        Classe sixiemeB = getOrCreateClasse("6ème B");
        Classe cinquiemeA = getOrCreateClasse("5ème A");
        Classe cinquiemeB = getOrCreateClasse("5ème B");
        Classe quatriemeA = getOrCreateClasse("4ème A");
        Classe troisiemeA = getOrCreateClasse("3ème A");

        // Matières (get or create)
        Matiere mathematiques = getOrCreateMatiere("Mathématiques");
        Matiere francais = getOrCreateMatiere("Français");

        // Dirigeant (get or create by email)
        var existingAdmin = dirigeantRepository.findByEmail("admin@gmail.com");
        if (existingAdmin.isEmpty()) {
            Dirigeant d = Dirigeant.builder()
                    .nom("Admin")
                    .prenom("Système")
                    .email("admin@gmail.com")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.ADMIN)
                    .build();
            dirigeantRepository.save(d);
        }

        // Enseignant (get or create by email)
        var existingTeacher = utilisateurRepository.findByEmail("prof@etab.ci");
        if (existingTeacher.isEmpty()) {
            Enseignant e = Enseignant.builder()
                    .nom("Martin")
                    .prenom("Pierre")
                    .email("prof@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.TEACHER)
                    .build();
            enseignantRepository.save(e);
        }

        // Parent (get or create by email)
        Parent parent = null;
        var existingParent = utilisateurRepository.findByEmail("parent@etab.ci");
        if (existingParent.isPresent()) {
            parent = (Parent) existingParent.get();
        } else {
            Parent p = Parent.builder()
                    .nom("Dupont")
                    .prenom("Marie")
                    .email("parent@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.PARENT)
                    .build();
            parent = parentRepository.save(p);
        }

        // Élèves (get or create by email) - veiller à remplir 'nationalite'
        Eleve eleve = null;
        var existingEleve = utilisateurRepository.findByEmail("eleve@etab.ci");
        if (existingEleve.isPresent()) {
            eleve = (Eleve) existingEleve.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Dupont")
                    .prenom("Jean")
                    .email("eleve@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(sixiemeA)
                    .nationalite("CIV")
                    .build();
            e = eleveRepository.save(e);
            e.setParent(parent);
            eleve = eleveRepository.save(e);
        }

        Eleve eleve2 = null;
        var existingEleve2 = utilisateurRepository.findByEmail("sophie@etab.ci");
        if (existingEleve2.isPresent()) {
            eleve2 = (Eleve) existingEleve2.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Durant")
                    .prenom("Sophie")
                    .email("sophie@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(sixiemeA)
                    .nationalite("CIV")
                    .build();
            eleve2 = eleveRepository.save(e);
        }

        Eleve eleve3 = null;
        var existingEleve3 = utilisateurRepository.findByEmail("lucas@etab.ci");
        if (existingEleve3.isPresent()) {
            eleve3 = (Eleve) existingEleve3.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Moreau")
                    .prenom("Lucas")
                    .email("lucas@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(cinquiemeB)
                    .nationalite("CIV")
                    .build();
            eleve3 = eleveRepository.save(e);
        }

        Eleve eleve4 = null;
        var existingEleve4 = utilisateurRepository.findByEmail("emma@etab.ci");
        if (existingEleve4.isPresent()) {
            eleve4 = (Eleve) existingEleve4.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Bernard")
                    .prenom("Emma")
                    .email("emma@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(sixiemeB)
                    .nationalite("CIV")
                    .build();
            eleve4 = eleveRepository.save(e);
        }

        Eleve eleve5 = null;
        var existingEleve5 = utilisateurRepository.findByEmail("thomas@etab.ci");
        if (existingEleve5.isPresent()) {
            eleve5 = (Eleve) existingEleve5.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Petit")
                    .prenom("Thomas")
                    .email("thomas@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(cinquiemeA)
                    .nationalite("CIV")
                    .build();
            eleve5 = eleveRepository.save(e);
        }

        Eleve eleve6 = null;
        var existingEleve6 = utilisateurRepository.findByEmail("lea@etab.ci");
        if (existingEleve6.isPresent()) {
            eleve6 = (Eleve) existingEleve6.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Robert")
                    .prenom("Léa")
                    .email("lea@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(quatriemeA)
                    .nationalite("CIV")
                    .build();
            eleve6 = eleveRepository.save(e);
        }

        Eleve eleve7 = null;
        var existingEleve7 = utilisateurRepository.findByEmail("hugo@etab.ci");
        if (existingEleve7.isPresent()) {
            eleve7 = (Eleve) existingEleve7.get();
        } else {
            Eleve e = Eleve.builder()
                    .nom("Richard")
                    .prenom("Hugo")
                    .email("hugo@etab.ci")
                    .motDePasse(passwordEncoder.encode("123456"))
                    .role(UserRole.STUDENT)
                    .classe(troisiemeA)
                    .nationalite("CIV")
                    .build();
            eleve7 = eleveRepository.save(e);
        }

        // Notes et absences de test : créées une seule fois par élève
        createTestNotes(eleve, mathematiques, francais);
        createTestNotes(eleve2, mathematiques, francais);
        createTestNotes(eleve3, mathematiques, francais);
        createTestNotes(eleve4, mathematiques, francais);
        createTestNotes(eleve5, mathematiques, francais);
        createTestNotes(eleve6, mathematiques, francais);
        createTestNotes(eleve7, mathematiques, francais);

        // Créer des absences de test
        createTestAbsences(eleve);
        createTestAbsences(eleve2);
        createTestAbsences(eleve3);
        createTestAbsences(eleve4);
        createTestAbsences(eleve5);
        createTestAbsences(eleve6);
        createTestAbsences(eleve7);

        log.info("=== DONNÉES DE TEST CRÉÉES/MISES À JOUR ===");
        log.info("Total utilisateurs : " + utilisateurRepository.count());
    }

    private Classe getOrCreateClasse(String nom) {
        return classeRepository.findAll().stream()
                .filter(c -> nom.equals(c.getNom()))
                .findFirst()
                .orElseGet(() -> classeRepository.save(Classe.builder().nom(nom).build()));
    }

    private Matiere getOrCreateMatiere(String nom) {
        return matiereRepository.findAll().stream()
                .filter(m -> nom.equals(m.getNom()))
                .findFirst()
                .orElseGet(() -> matiereRepository.save(Matiere.builder().nom(nom).build()));
    }

    private void createTestNotes(Eleve eleve, Matiere mathematiques, Matiere francais) {
        if (noteRepository.existsByEleve(eleve)) {
            return; // déjà créées lors d'un démarrage précédent
        }
        // Notes Trimestre 1 - Mathématiques
        Note noteM1T1 = Note.builder()
                .eleve(eleve)
                .matiere(mathematiques)
                .valeur(15.5)
                .appreciation("Bon travail")
                .type(GradeType.HOMEWORK)
                .trimestre(Trimestre.TRIMESTRE1)
                .build();
        noteRepository.save(noteM1T1);

        Note noteM2T1 = Note.builder()
                .eleve(eleve)
                .matiere(mathematiques)
                .valeur(12.0)
                .appreciation("Peut mieux faire")
                .type(GradeType.TEST)
                .trimestre(Trimestre.TRIMESTRE1)
                .build();
        noteRepository.save(noteM2T1);

        // Notes Trimestre 1 - Français
        Note noteF1T1 = Note.builder()
                .eleve(eleve)
                .matiere(francais)
                .valeur(16.0)
                .appreciation("Très bon travail")
                .type(GradeType.HOMEWORK)
                .trimestre(Trimestre.TRIMESTRE1)
                .build();
        noteRepository.save(noteF1T1);

        // Notes Trimestre 2 - Mathématiques
        Note noteM1T2 = Note.builder()
                .eleve(eleve)
                .matiere(mathematiques)
                .valeur(13.5)
                .appreciation("En progression")
                .type(GradeType.HOMEWORK)
                .trimestre(Trimestre.TRIMESTRE2)
                .build();
        noteRepository.save(noteM1T2);

        // Notes Trimestre 2 - Français
        Note noteF1T2 = Note.builder()
                .eleve(eleve)
                .matiere(francais)
                .valeur(14.5)
                .appreciation("Satisfaisant")
                .type(GradeType.TEST)
                .trimestre(Trimestre.TRIMESTRE2)
                .build();
        noteRepository.save(noteF1T2);
    }

    private void createTestAbsences(Eleve eleve) {
        if (absenceRepository.existsByEleve(eleve)) {
            return; // déjà créées lors d'un démarrage précédent
        }
        // Absence justifiée
        Absence absence1 = Absence.builder()
                .eleve(eleve)
                .date(LocalDate.now().minusDays(5))
                .type(AbsenceType.ABSENCE)
                .statut(AbsenceStatus.JUSTIFIED)
                .build();
        absenceRepository.save(absence1);

        // Retard non justifié
        Absence absence2 = Absence.builder()
                .eleve(eleve)
                .date(LocalDate.now().minusDays(3))
                .type(AbsenceType.LATE)
                .statut(AbsenceStatus.UNJUSTIFIED)
                .build();
        absenceRepository.save(absence2);

        // Absence non justifiée plus ancienne
        Absence absence3 = Absence.builder()
                .eleve(eleve)
                .date(LocalDate.now().minusDays(10))
                .type(AbsenceType.ABSENCE)
                .statut(AbsenceStatus.UNJUSTIFIED)
                .build();
        absenceRepository.save(absence3);
    }
}
