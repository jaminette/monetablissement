package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ParentDTO;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.AnneeScolaireService;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ParentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

/** Espace Direction (Angular) : fiche d'un élève (inscription, modification, parcours). */
@RestController
@RequestMapping("/web-api/direction/eleves")
@RequiredArgsConstructor
public class FicheEleveWebController {

    static final int MDP_MIN = 8;

    private final EleveService eleveService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurs;
    private final AnneeScolaireService annees;
    private final ParametresService parametres;
    private final PhotoService photos;
    private final JournalService journal;

    public record Ref(Long id, String nom) {}
    public record ParentCourt(Long id, String nom, String email) {}
    public record Choix(String libelle, List<Ref> classes, List<ParentCourt> parents) {}
    public record Annee(String annee, String classe, Double moyenne, Integer rang, String decision, String decisionLibelle, String classeSuivante) {}
    public record Fiche(Long id, String prenom, String nom, String sexe, String nationalite, LocalDate dateNaissance, String lieuNaissance,
                        Long classeId, String classe, String matricule, String eleveCode, String email, String telephone, String adresse,
                        String ville, String pays, String profession, String photo, boolean compteOuvert, Long parentId, String parent,
                        List<Annee> parcours) {}
    /** Saisie : motDePasse et parent seulement à l'inscription ; modeParent = existant, nouveau ou aucun. */
    public record Saisie(String prenom, String nom, String sexe, String nationalite, LocalDate dateNaissance, String lieuNaissance, Long classeId,
                         String matricule, String eleveCode, String email, String motDePasse, String telephone, String adresse, String ville,
                         String pays, String profession, String modeParent, Long parentId, NouveauParent parent) {}
    public record NouveauParent(String prenom, String nom, String email, String motDePasse, String sexe, String telephone, LocalDate dateNaissance,
                                String lieuNaissance, String profession, String adresse, String ville, String pays, String typeDocumentIdentite,
                                String numeroDocumentIdentite, String compteBancaireId, Boolean compteBancaireActif, LocalDate dateCreationCompteBancaire) {}

    @GetMapping("/choix")
    public Choix choix() {
        return new Choix(parametres.libelleEleve(),
                classeService.getAllClasses().stream().map(c -> new Ref(c.getId(), c.getNom())).sorted(Comparator.comparing(Ref::nom, String.CASE_INSENSITIVE_ORDER)).toList(),
                parentService.getAllParents().stream().map(p -> new ParentCourt(p.getId(), p.getPrenom() + " " + p.getNom(), p.getEmail()))
                        .sorted(Comparator.comparing(ParentCourt::nom, String.CASE_INSENSITIVE_ORDER)).toList());
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Fiche fiche(@PathVariable Long id) {
        var e = eleveRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Élève introuvable."));
        var parcours = annees.parcours(id).stream().map(s -> new Annee(s.getAnnee().getLibelle(), s.getClasse() != null ? s.getClasse().getNom() : null,
                s.getMoyenneAnnuelle(), s.getRang(), s.getDecision() != null ? s.getDecision().name() : null,
                s.getDecision() != null ? s.getDecision().getLibelle() : null, s.getClasseSuivante() != null ? s.getClasseSuivante().getNom() : null)).toList();
        var p = e.getParent();
        return new Fiche(e.getId(), e.getPrenom(), e.getNom(), PersonnesWebController.sexe(e.getSexe()), e.getNationalite(), e.getDateNaissance(),
                e.getLieuNaissance(), e.getClasse() != null ? e.getClasse().getId() : null, e.getClasse() != null ? e.getClasse().getNom() : null,
                e.getMatricule(), e.getEleveCode(), e.getEmail(), e.getTelephone(), e.getAdresse(), e.getVille(), e.getPays(), e.getProfession(),
                PhotoService.url(e.getPhotoPath()), StringUtils.hasText(e.getBankAccountNumber()), p != null ? p.getId() : null,
                p != null ? p.getPrenom() + " " + p.getNom() : null, parcours);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Fiche inscrire(@RequestPart("donnees") Saisie s, @RequestPart(value = "photo", required = false) MultipartFile photo) {
        controler(s, null);
        if (s.motDePasse() == null || s.motDePasse().length() < MDP_MIN) {
            throw new IllegalArgumentException("Le mot de passe de l'élève doit contenir au moins " + MDP_MIN + " caractères.");
        }
        Long parentId = null;
        String mode = s.modeParent() == null ? "aucun" : s.modeParent();
        switch (mode) {
            case "existant" -> {
                if (s.parentId() == null) throw new IllegalArgumentException("Choisissez le parent, ou « Plus tard ».");
                parentService.getParentById(s.parentId());
                parentId = s.parentId();
            }
            case "nouveau" -> parentId = creerParent(s.parent(), s.email());
            case "aucun" -> { }
            default -> throw new IllegalArgumentException("Choix du parent inconnu.");
        }
        var dto = EleveDTO.builder().build();
        remplir(dto, s);
        if (photo != null && !photo.isEmpty()) dto.setPhotoPath(photos.enregistrer(photo, "eleves"));
        var cree = eleveService.addEleveComplet(dto, s.motDePasse(), parentId);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Élève « " + dto.getPrenom() + " " + dto.getNom() + " » inscrit"
                + ("nouveau".equals(mode) ? " (parent créé également)" : ""));
        return fiche(cree.getId());
    }

    @PostMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Fiche modifier(@PathVariable Long id, @RequestPart("donnees") Saisie s, @RequestPart(value = "photo", required = false) MultipartFile photo) {
        eleveRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Élève introuvable."));
        controler(s, id);
        var dto = eleveService.getEleveById(id);
        remplir(dto, s);
        if (photo != null && !photo.isEmpty()) dto.setPhotoPath(photos.enregistrer(photo, "eleves"));
        eleveService.updateEleve(id, dto);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Élève « " + dto.getPrenom() + " " + dto.getNom() + " » modifié");
        return fiche(id);
    }

    private void controler(Saisie s, Long id) {
        if (!StringUtils.hasText(s.prenom()) || !StringUtils.hasText(s.nom())) throw new IllegalArgumentException("Le prénom et le nom sont obligatoires.");
        if (!StringUtils.hasText(s.nationalite())) throw new IllegalArgumentException("Indiquez la nationalité.");
        if (s.classeId() == null) throw new IllegalArgumentException("Choisissez la classe.");
        if (s.dateNaissance() != null && s.dateNaissance().isAfter(LocalDate.now())) throw new IllegalArgumentException("La date de naissance ne peut pas être dans le futur.");
        email(s.email(), id);
    }

    private void email(String email, Long id) {
        if (!StringUtils.hasText(email) || !email.trim().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException("Adresse e-mail invalide.");
        utilisateurs.findByEmail(email.trim().toLowerCase(Locale.ROOT)).filter(u -> !u.getId().equals(id)).ifPresent(u -> {
            throw new IllegalArgumentException("L'adresse " + email.trim() + " est déjà utilisée par un autre compte.");
        });
    }

    private Long creerParent(NouveauParent p, String emailEleve) {
        if (p == null || !StringUtils.hasText(p.prenom()) || !StringUtils.hasText(p.nom())) throw new IllegalArgumentException("Le prénom et le nom du parent sont obligatoires.");
        email(p.email(), null);
        if (emailEleve != null && p.email().trim().equalsIgnoreCase(emailEleve.trim())) {
            throw new IllegalArgumentException("Le parent et l'élève doivent avoir deux adresses e-mail différentes.");
        }
        if (p.motDePasse() == null || p.motDePasse().length() < MDP_MIN) {
            throw new IllegalArgumentException("Le mot de passe du parent doit contenir au moins " + MDP_MIN + " caractères.");
        }
        var dto = ParentDTO.builder().prenom(p.prenom().trim()).nom(p.nom().trim()).email(p.email().trim().toLowerCase(Locale.ROOT))
                .sexe(PersonnesWebController.sexe(p.sexe())).telephone(t(p.telephone())).adresse(t(p.adresse())).ville(t(p.ville())).pays(t(p.pays()))
                .dateNaissance(p.dateNaissance()).lieuNaissance(t(p.lieuNaissance())).profession(t(p.profession()))
                .typeDocumentIdentite(t(p.typeDocumentIdentite())).numeroDocumentIdentite(t(p.numeroDocumentIdentite()))
                .compteBancaireId(t(p.compteBancaireId())).compteBancaireActif(p.compteBancaireActif())
                .dateCreationCompteBancaire(p.dateCreationCompteBancaire()).build();
        return parentService.addParentComplet(dto, p.motDePasse()).getId();
    }

    private void remplir(EleveDTO d, Saisie s) {
        d.setPrenom(s.prenom().trim());
        d.setNom(s.nom().trim());
        d.setEmail(s.email().trim().toLowerCase(Locale.ROOT));
        d.setSexe(PersonnesWebController.sexe(s.sexe()));
        d.setNationalite(t(s.nationalite()));
        d.setDateNaissance(s.dateNaissance());
        d.setLieuNaissance(t(s.lieuNaissance()));
        d.setMatricule(t(s.matricule()));
        d.setEleveCode(t(s.eleveCode()));
        d.setTelephone(t(s.telephone()));
        d.setAdresse(t(s.adresse()));
        d.setVille(t(s.ville()));
        d.setPays(t(s.pays()));
        d.setProfession(t(s.profession()));
        d.setClasse(ClasseDTO.builder().id(s.classeId()).build());
    }

    private static String t(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
