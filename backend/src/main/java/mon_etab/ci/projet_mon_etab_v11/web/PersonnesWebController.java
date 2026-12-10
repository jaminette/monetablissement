package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.*;

/** Espace Direction (Angular) : enseignants et parents. */
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class PersonnesWebController {

    private final EnseignantService enseignantService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final MatiereService matiereService;
    private final UtilisateurRepository utilisateurs;
    private final PhotoService photos;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}

    /** Champs communs (identité, coordonnées, banque) ; sexe : M, F ou vide. */
    public record Enseignant(Long id, String prenom, String nom, String email, String motDePasse, String telephone, String sexe, String adresse,
                             String ville, String pays, LocalDate dateNaissance, String lieuNaissance, String profession, String specialite,
                             Integer anneesExperience, Double salaire, LocalDate dateEmbauche, String numeroMatricule, String typeDocumentIdentite,
                             String numeroDocumentIdentite, String compteBancaireId, Boolean compteBancaireActif, LocalDate dateCreationCompteBancaire,
                             String photo, List<Long> classeIds, List<Long> matiereIds, List<Ref> classes, List<Ref> matieres) {}

    public record Choix(List<Ref> classes, List<Ref> matieres) {}

    // ---------- Enseignants ----------

    private static Enseignant ens(EnseignantDTO e) {
        var classes = e.getClasses() == null ? List.<Ref>of() : e.getClasses().stream().map(c -> new Ref(c.getId(), c.getNom())).toList();
        var matieres = e.getMatieres() == null ? List.<Ref>of() : e.getMatieres().stream().map(m -> new Ref(m.getId(), m.getNom())).toList();
        return new Enseignant(e.getId(), e.getPrenom(), e.getNom(), e.getEmail(), null, e.getTelephone(), sexe(e.getSexe()), e.getAdresse(),
                e.getVille(), e.getPays(), e.getDateNaissance(), e.getLieuNaissance(), e.getProfession(), e.getSpecialite(), e.getAnneesExperience(),
                e.getSalaire(), e.getDateEmbauche(), e.getNumeroMatricule(), e.getTypeDocumentIdentite(), e.getNumeroDocumentIdentite(),
                e.getCompteBancaireId(), e.getCompteBancaireActif(), e.getDateCreationCompteBancaire(), PhotoService.url(e.getPhotoPath()),
                classes.stream().map(Ref::id).toList(), matieres.stream().map(Ref::id).toList(), classes, matieres);
    }

    @GetMapping("/enseignants")
    public List<Enseignant> enseignants() {
        return enseignantService.getAllEnseignants().stream().map(PersonnesWebController::ens)
                .sorted(Comparator.comparing((Enseignant e) -> Objects.toString(e.nom(), ""), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(e -> Objects.toString(e.prenom(), ""), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @GetMapping("/enseignants/choix")
    public Choix choix() {
        return new Choix(
                classeService.getAllClasses().stream().map(c -> new Ref(c.getId(), c.getNom())).sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList(),
                matiereService.getAllMatieres().stream().map(m -> new Ref(m.getId(), m.getNom())).sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList());
    }

    @GetMapping("/enseignants/{id}")
    public Enseignant enseignant(@PathVariable Long id) {
        return ens(enseignantService.getEnseignantById(id));
    }

    @PostMapping(value = "/enseignants", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Enseignant creerEnseignant(@RequestPart("donnees") Enseignant s, @RequestPart(value = "photo", required = false) MultipartFile photo) {
        identite(s.prenom(), s.nom(), s.email(), null);
        if (s.motDePasse() == null || s.motDePasse().length() < 8) throw new IllegalArgumentException("Le mot de passe doit contenir au moins 8 caractères.");
        var dto = EnseignantDTO.builder().build();
        remplir(dto, s);
        if (photo != null && !photo.isEmpty()) dto.setPhotoPath(photos.enregistrer(photo, "enseignants"));
        var cree = enseignantService.addEnseignantComplet(dto, s.motDePasse(), liste(s.classeIds()), liste(s.matiereIds()));
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Enseignant « " + dto.getPrenom() + " " + dto.getNom() + " » créé");
        return ens(cree != null ? cree : dto);
    }

    @PostMapping(value = "/enseignants/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Enseignant modifierEnseignant(@PathVariable Long id, @RequestPart("donnees") Enseignant s,
                                         @RequestPart(value = "photo", required = false) MultipartFile photo) {
        identite(s.prenom(), s.nom(), s.email(), id);
        var dto = enseignantService.getEnseignantById(id);
        remplir(dto, s);
        if (photo != null && !photo.isEmpty()) dto.setPhotoPath(photos.enregistrer(photo, "enseignants"));
        // Listes vides (et non nulles) : décocher toutes les classes les retire bien
        dto.setClasses(liste(s.classeIds()).stream().map(c -> ClasseDTO.builder().id(c).build()).toList());
        dto.setMatieres(liste(s.matiereIds()).stream().map(m -> MatiereDTO.builder().id(m).build()).toList());
        enseignantService.updateEnseignant(id, dto);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Enseignant « " + dto.getPrenom() + " " + dto.getNom() + " » modifié");
        return ens(enseignantService.getEnseignantById(id));
    }

    @DeleteMapping("/enseignants/{id}")
    public void supprimerEnseignant(@PathVariable Long id) {
        var e = enseignantService.getEnseignantById(id);
        enseignantService.deleteEnseignant(id);
        journal.noter(DomaineJournal.SCOLARITE, "Suppression", "Enseignant « " + e.getPrenom() + " " + e.getNom() + " » supprimé");
    }

    private static void remplir(EnseignantDTO d, Enseignant s) {
        d.setPrenom(s.prenom().trim());
        d.setNom(s.nom().trim());
        d.setEmail(s.email().trim().toLowerCase(Locale.ROOT));
        d.setTelephone(t(s.telephone()));
        d.setSexe(sexe(s.sexe()));
        d.setAdresse(t(s.adresse()));
        d.setVille(t(s.ville()));
        d.setPays(t(s.pays()));
        d.setDateNaissance(s.dateNaissance());
        d.setLieuNaissance(t(s.lieuNaissance()));
        d.setProfession(t(s.profession()));
        d.setSpecialite(t(s.specialite()));
        if (s.anneesExperience() != null && s.anneesExperience() < 0) throw new IllegalArgumentException("Les années d'expérience ne peuvent pas être négatives.");
        d.setAnneesExperience(s.anneesExperience());
        if (s.salaire() != null && s.salaire() < 0) throw new IllegalArgumentException("Le salaire ne peut pas être négatif.");
        d.setSalaire(s.salaire());
        d.setDateEmbauche(s.dateEmbauche());
        d.setNumeroMatricule(t(s.numeroMatricule()));
        d.setTypeDocumentIdentite(t(s.typeDocumentIdentite()));
        d.setNumeroDocumentIdentite(t(s.numeroDocumentIdentite()));
        d.setCompteBancaireId(t(s.compteBancaireId()));
        d.setCompteBancaireActif(s.compteBancaireActif());
        d.setDateCreationCompteBancaire(s.dateCreationCompteBancaire());
    }

    // ---------- Parents ----------

    public record EnfantCourt(Long id, String prenom, String nom, String classe) {}

    public record Parent(Long id, String prenom, String nom, String email, String telephone, String sexe, String adresse, String ville, String pays,
                         LocalDate dateNaissance, String lieuNaissance, String profession, String typeDocumentIdentite, String numeroDocumentIdentite,
                         String compteBancaireId, Boolean compteBancaireActif, LocalDate dateCreationCompteBancaire, List<EnfantCourt> enfants) {}

    private static Parent parent(ParentDTO p) {
        var enfants = p.getEnfants() == null ? List.<EnfantCourt>of() : p.getEnfants().stream()
                .map(e -> new EnfantCourt(e.getId(), e.getPrenom(), e.getNom(), e.getClasse() == null ? null : e.getClasse().getNom())).toList();
        return new Parent(p.getId(), p.getPrenom(), p.getNom(), p.getEmail(), p.getTelephone(), sexe(p.getSexe()), p.getAdresse(), p.getVille(),
                p.getPays(), p.getDateNaissance(), p.getLieuNaissance(), p.getProfession(), p.getTypeDocumentIdentite(), p.getNumeroDocumentIdentite(),
                p.getCompteBancaireId(), p.getCompteBancaireActif(), p.getDateCreationCompteBancaire(), enfants);
    }

    @GetMapping("/parents")
    public List<Parent> parents() {
        return parentService.getAllParents().stream().map(PersonnesWebController::parent)
                .sorted(Comparator.comparing((Parent p) -> Objects.toString(p.nom(), ""), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(p -> Objects.toString(p.prenom(), ""), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @GetMapping("/parents/{id}")
    public Parent parent(@PathVariable Long id) {
        return parent(parentService.getParentById(id));
    }

    @PutMapping("/parents/{id}")
    public Parent modifierParent(@PathVariable Long id, @RequestBody Parent s) {
        identite(s.prenom(), s.nom(), s.email(), id);
        var dto = ParentDTO.builder().prenom(s.prenom().trim()).nom(s.nom().trim()).email(s.email().trim().toLowerCase(Locale.ROOT))
                .telephone(t(s.telephone())).sexe(sexe(s.sexe())).adresse(t(s.adresse())).ville(t(s.ville())).pays(t(s.pays()))
                .dateNaissance(s.dateNaissance()).lieuNaissance(t(s.lieuNaissance())).profession(t(s.profession()))
                .typeDocumentIdentite(t(s.typeDocumentIdentite())).numeroDocumentIdentite(t(s.numeroDocumentIdentite()))
                .compteBancaireId(t(s.compteBancaireId())).compteBancaireActif(s.compteBancaireActif())
                .dateCreationCompteBancaire(s.dateCreationCompteBancaire()).build();
        parentService.updateParent(id, dto);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Parent « " + dto.getPrenom() + " " + dto.getNom() + " » modifié");
        return parent(parentService.getParentById(id));
    }

    @DeleteMapping("/parents/{id}")
    public void supprimerParent(@PathVariable Long id) {
        var p = parentService.getParentById(id);
        if (p.getEnfants() != null && !p.getEnfants().isEmpty()) {
            throw new IllegalStateException("Impossible de supprimer « " + p.getPrenom() + " " + p.getNom() + " » : "
                    + p.getEnfants().size() + " enfant(s) y sont rattachés. Rattachez-les à un autre parent d'abord.");
        }
        parentService.deleteParent(id);
        journal.noter(DomaineJournal.SCOLARITE, "Suppression", "Parent « " + p.getPrenom() + " " + p.getNom() + " » supprimé");
    }

    // ---------- Outils ----------

    private void identite(String prenom, String nom, String email, Long id) {
        if (!StringUtils.hasText(prenom) || !StringUtils.hasText(nom)) throw new IllegalArgumentException("Le prénom et le nom sont obligatoires.");
        if (!StringUtils.hasText(email) || !email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("Adresse e-mail invalide.");
        utilisateurs.findByEmail(email.trim().toLowerCase(Locale.ROOT)).filter(u -> !u.getId().equals(id)).ifPresent(u -> {
            throw new IllegalArgumentException("L'adresse " + email.trim() + " est déjà utilisée par un autre compte.");
        });
    }

    /** Stocké en M/F (anciens formulaires : HOMME/FEMME…). */
    static String sexe(String s) {
        if (!StringUtils.hasText(s)) return null;
        String v = s.trim().toUpperCase(Locale.ROOT);
        if (v.startsWith("M") || v.startsWith("H")) return "M";
        if (v.startsWith("F")) return "F";
        return null;
    }

    private static String t(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private static List<Long> liste(List<Long> l) {
        return l == null ? List.of() : l.stream().filter(Objects::nonNull).distinct().toList();
    }
}
