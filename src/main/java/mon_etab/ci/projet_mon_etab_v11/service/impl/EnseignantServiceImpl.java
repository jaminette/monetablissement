package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EnseignantService;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;
import mon_etab.ci.projet_mon_etab_v11.service.inter.BankIntegrationService;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountRequest;
import mon_etab.ci.projet_mon_etab_v11.dto.CreateAccountResponse;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional
public class EnseignantServiceImpl implements EnseignantService {

    private final EnseignantRepository enseignantRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final PasswordEncoder passwordEncoder;
    private final BankIntegrationService bankIntegrationService;

    @Override
    public EnseignantDTO addEnseignant(EnseignantDTO dto) {
        Enseignant enseignant = Enseignant.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .telephone(dto.getTelephone())
                .sexe(dto.getSexe())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .pays(dto.getPays())
                .dateNaissance(dto.getDateNaissance())
                .lieuNaissance(dto.getLieuNaissance())
                .profession(dto.getProfession())
                .build();

        if (dto.getClasses() != null) {
            List<Classe> classes = dto.getClasses().stream()
                    .map(c -> classeRepository.findById(c.getId())
                            .orElseThrow(() -> new RuntimeException("Classe non trouvée")))
                    .collect(Collectors.toList());
            enseignant.setClasses(classes);
        }

        if (dto.getMatieres() != null) {
            List<Matiere> matieres = dto.getMatieres().stream()
                    .map(m -> matiereRepository.findById(m.getId())
                            .orElseThrow(() -> new RuntimeException("Matière non trouvée")))
                    .collect(Collectors.toList());
            enseignant.setMatieres(matieres);
        }

        Enseignant saved = enseignantRepository.save(enseignant);

        try {
            CreateAccountRequest req = CreateAccountRequest.builder()
                    .personId(saved.getId())
                    .personType("TEACHER")
                    .firstName(saved.getPrenom())
                    .lastName(saved.getNom())
                    .email(saved.getEmail())
                    .phone(saved.getTelephone())
                    .address(saved.getAdresse())
                    .build();
            CreateAccountResponse resp = bankIntegrationService.createPersonalAccount(req);
            if (resp != null && resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                saved.setCompteBancaireId(resp.getAccountId());
                saved.setCompteBancaireActif(Boolean.TRUE);
                saved.setDateCreationCompteBancaire(LocalDate.now());
                enseignantRepository.save(saved);
            }
        } catch (Exception e) {
            // log si un logger est disponible, sinon ignorer
        }

        return mapToDTO(saved);
    }

    @Override
    public EnseignantDTO addEnseignantComplet(EnseignantDTO dto, String motDePasse, List<Long> classeIds, List<Long> matiereIds) {
        Enseignant enseignant = Enseignant.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .motDePasse(passwordEncoder.encode(motDePasse))
                .role(UserRole.TEACHER)
                .telephone(dto.getTelephone())
                .sexe(dto.getSexe())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .pays(dto.getPays())
                .dateNaissance(dto.getDateNaissance())
                .lieuNaissance(dto.getLieuNaissance())
                .profession(dto.getProfession())
                .specialite(dto.getSpecialite())
                .photoPath(dto.getPhotoPath())
                .typeDocumentIdentite(dto.getTypeDocumentIdentite())
                .numeroDocumentIdentite(dto.getNumeroDocumentIdentite())
                .compteBancaireId(dto.getCompteBancaireId())
                .compteBancaireActif(dto.getCompteBancaireActif())
                .dateCreationCompteBancaire(dto.getDateCreationCompteBancaire())
                .build();

        if (classeIds != null && !classeIds.isEmpty()) {
            List<Classe> classes = classeIds.stream()
                    .map(id -> classeRepository.findById(id)
                            .orElseThrow(() -> new RuntimeException("Classe non trouvée avec l'ID: " + id)))
                    .collect(Collectors.toList());
            enseignant.setClasses(classes);
        }

        if (matiereIds != null && !matiereIds.isEmpty()) {
            List<Matiere> matieres = matiereIds.stream()
                    .map(id -> matiereRepository.findById(id)
                            .orElseThrow(() -> new RuntimeException("Matière non trouvée avec l'ID: " + id)))
                    .collect(Collectors.toList());
            enseignant.setMatieres(matieres);
        }

        Enseignant saved = enseignantRepository.save(enseignant);

        try {
            CreateAccountRequest req = CreateAccountRequest.builder()
                    .personId(saved.getId())
                    .personType("TEACHER")
                    .firstName(saved.getPrenom())
                    .lastName(saved.getNom())
                    .email(saved.getEmail())
                    .phone(saved.getTelephone())
                    .address(saved.getAdresse())
                    .build();
            CreateAccountResponse resp = bankIntegrationService.createPersonalAccount(req);
            if (resp != null && resp.getAccountId() != null && !resp.getAccountId().isBlank()) {
                saved.setCompteBancaireId(resp.getAccountId());
                saved.setCompteBancaireActif(Boolean.TRUE);
                saved.setDateCreationCompteBancaire(LocalDate.now());
                enseignantRepository.save(saved);
            }
        } catch (Exception e) {
            // log si nécessaire
        }

        return mapToDTO(saved);
    }

    @Override
    public EnseignantDTO updateEnseignant(Long id, EnseignantDTO dto) {
        Enseignant enseignant = enseignantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));

        enseignant.setNom(dto.getNom());
        enseignant.setPrenom(dto.getPrenom());
        enseignant.setEmail(dto.getEmail());
        enseignant.setTelephone(dto.getTelephone());
        enseignant.setSexe(dto.getSexe());
        enseignant.setAdresse(dto.getAdresse());
        enseignant.setVille(dto.getVille());
        enseignant.setPays(dto.getPays());
        enseignant.setDateNaissance(dto.getDateNaissance());
        enseignant.setLieuNaissance(dto.getLieuNaissance());
        enseignant.setProfession(dto.getProfession());

        if (dto.getClasses() != null) {
            List<Classe> classes = dto.getClasses().stream()
                    .map(c -> classeRepository.findById(c.getId())
                            .orElseThrow(() -> new RuntimeException("Classe non trouvée")))
                    .collect(Collectors.toList());
            enseignant.setClasses(classes);
        }

        if (dto.getMatieres() != null) {
            List<Matiere> matieres = dto.getMatieres().stream()
                    .map(m -> matiereRepository.findById(m.getId())
                            .orElseThrow(() -> new RuntimeException("Matière non trouvée")))
                    .collect(Collectors.toList());
            enseignant.setMatieres(matieres);
        }

        enseignant.setTypeDocumentIdentite(dto.getTypeDocumentIdentite());
        enseignant.setNumeroDocumentIdentite(dto.getNumeroDocumentIdentite());
        enseignant.setCompteBancaireId(dto.getCompteBancaireId());
        enseignant.setCompteBancaireActif(dto.getCompteBancaireActif());
        enseignant.setDateCreationCompteBancaire(dto.getDateCreationCompteBancaire());

        return mapToDTO(enseignantRepository.save(enseignant));
    }

    @Override
    public void deleteEnseignant(Long id) {
        enseignantRepository.deleteById(id);
    }

    @Override
    public EnseignantDTO getEnseignantById(Long id) {
        Enseignant enseignant = enseignantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        return mapToDTO(enseignant);
    }

    @Override
    public EnseignantDTO getEnseignantByEmail(String email) {
        Enseignant enseignant = enseignantRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        return mapToDTO(enseignant);
    }

    @Override
    public List<EnseignantDTO> getAllEnseignants() {
        return enseignantRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EnseignantDTO> getEnseignantsByClasse(Long classeId) {
        return enseignantRepository.findByClasses_Id(classeId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EnseignantDTO> getEnseignantsByMatiere(Long matiereId) {
        return enseignantRepository.findByMatieres_Id(matiereId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EnseignantDTO> getEnseignantsByMatiereAndClasse(Long matiereId, Long classeId) {
        return enseignantRepository.findByMatieres_IdAndClasses_Id(matiereId, classeId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EnseignantDTO> searchEnseignantsByNom(String nom) {
        return enseignantRepository.findByNomContainingIgnoreCase(nom)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public EnseignantDTO mapToDTO(Enseignant enseignant) {
        return EnseignantDTO.builder()
                .id(enseignant.getId())
                .nom(enseignant.getNom())
                .prenom(enseignant.getPrenom())
                .email(enseignant.getEmail())
                .telephone(enseignant.getTelephone())
                .sexe(enseignant.getSexe())
                .adresse(enseignant.getAdresse())
                .ville(enseignant.getVille())
                .pays(enseignant.getPays())
                .dateNaissance(enseignant.getDateNaissance())
                .lieuNaissance(enseignant.getLieuNaissance())
                .profession(enseignant.getProfession())
                .specialite(enseignant.getSpecialite())
                .photoPath(enseignant.getPhotoPath())
                .typeDocumentIdentite(enseignant.getTypeDocumentIdentite())
                .numeroDocumentIdentite(enseignant.getNumeroDocumentIdentite())
                .compteBancaireId(enseignant.getCompteBancaireId())
                .compteBancaireActif(enseignant.getCompteBancaireActif())
                .dateCreationCompteBancaire(enseignant.getDateCreationCompteBancaire())
                .classes(enseignant.getClasses() != null ?
                        enseignant.getClasses().stream()
                                .map(c -> ClasseDTO.builder()
                                        .id(c.getId())
                                        .nom(c.getNom())
                                        .build())
                                .collect(Collectors.toList()) : null)
                .matieres(enseignant.getMatieres() != null ?
                        enseignant.getMatieres().stream()
                                .map(m -> new MatiereDTO(m.getId(), m.getNom()))
                                .collect(Collectors.toList()) : null)
                .build();
    }
}
