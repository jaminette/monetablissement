package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.ParentDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ParentService;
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
public class ParentServiceImpl implements ParentService {

    private final ParentRepository parentRepository;
    private final mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository eleveRepository;
    private final PasswordEncoder passwordEncoder;
    private final BankIntegrationService bankIntegrationService;

    @Override
    public ParentDTO addParent(ParentDTO dto) {
        Parent parent = Parent.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                // Champs hérités de Utilisateur
                .sexe(dto.getSexe())
                .telephone(dto.getTelephone())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .pays(dto.getPays())
                .dateNaissance(dto.getDateNaissance())
                .lieuNaissance(dto.getLieuNaissance())
                .profession(dto.getProfession())
                // Champs spécifiques Parent
                .typeDocumentIdentite(dto.getTypeDocumentIdentite())
                .numeroDocumentIdentite(dto.getNumeroDocumentIdentite())
                .compteBancaireId(dto.getCompteBancaireId())
                .compteBancaireActif(dto.getCompteBancaireActif())
                .dateCreationCompteBancaire(dto.getDateCreationCompteBancaire())
                .compteBancaireNumero(dto.getCompteBancaireNumero())
                .build();
        Parent saved = parentRepository.save(parent);

        // Auto-création du compte bancaire pour le parent (ne bloque pas en cas d'échec)
        try {
            CreateAccountRequest req = CreateAccountRequest.builder()
                    .personId(saved.getId())
                    .personType("PARENT")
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
                saved.setCompteBancaireNumero(resp.getAccountNumber());
                parentRepository.save(saved);
            }
        } catch (Exception e) {
            // ignorer pour ne pas bloquer la création
        }

        return mapToDTO(saved);
    }

    @Override
    public ParentDTO addParentComplet(ParentDTO dto, String motDePasse) {
        Parent parent = Parent.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .motDePasse(passwordEncoder.encode(motDePasse))
                .role(UserRole.PARENT)
                // Champs hérités de Utilisateur
                .sexe(dto.getSexe())
                .telephone(dto.getTelephone())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .pays(dto.getPays())
                .dateNaissance(dto.getDateNaissance())
                .lieuNaissance(dto.getLieuNaissance())
                .profession(dto.getProfession())
                // Champs spécifiques Parent
                .typeDocumentIdentite(dto.getTypeDocumentIdentite())
                .numeroDocumentIdentite(dto.getNumeroDocumentIdentite())
                .compteBancaireId(dto.getCompteBancaireId())
                .compteBancaireActif(dto.getCompteBancaireActif())
                .dateCreationCompteBancaire(dto.getDateCreationCompteBancaire())
                .compteBancaireNumero(dto.getCompteBancaireNumero())
                .build();
        Parent saved = parentRepository.save(parent);

        // Auto-création du compte bancaire pour le parent (ne bloque pas en cas d'échec)
        try {
            CreateAccountRequest req = CreateAccountRequest.builder()
                    .personId(saved.getId())
                    .personType("PARENT")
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
                saved.setCompteBancaireNumero(resp.getAccountNumber());
                parentRepository.save(saved);
            }
        } catch (Exception e) {
            // ignorer pour ne pas bloquer la création
        }

        return mapToDTO(saved);
    }

    @Override
    public ParentDTO updateParent(Long id, ParentDTO dto) {
        Parent parent = parentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Parent non trouvé"));

        parent.setNom(dto.getNom());
        parent.setPrenom(dto.getPrenom());
        parent.setEmail(dto.getEmail());
        // Champs hérités de Utilisateur
        parent.setSexe(dto.getSexe());
        parent.setTelephone(dto.getTelephone());
        parent.setAdresse(dto.getAdresse());
        parent.setVille(dto.getVille());
        parent.setPays(dto.getPays());
        parent.setDateNaissance(dto.getDateNaissance());
        parent.setLieuNaissance(dto.getLieuNaissance());
        parent.setProfession(dto.getProfession());
        // Champs spécifiques Parent
        parent.setTypeDocumentIdentite(dto.getTypeDocumentIdentite());
        parent.setNumeroDocumentIdentite(dto.getNumeroDocumentIdentite());
        parent.setCompteBancaireId(dto.getCompteBancaireId());
        parent.setCompteBancaireActif(dto.getCompteBancaireActif());
        parent.setDateCreationCompteBancaire(dto.getDateCreationCompteBancaire());
        parent.setCompteBancaireNumero(dto.getCompteBancaireNumero());

        return mapToDTO(parentRepository.save(parent));
    }

    @Override
    public ParentDTO getParentById(Long id) {
        Parent parent = parentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Parent non trouvé"));
        return mapToDTO(parent);
    }

    @Override
    public ParentDTO getParentByEmail(String email) {
        Parent parent = parentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Parent non trouvé avec l'email: " + email));
        return mapToDTO(parent);
    }

    @Override
    public List<ParentDTO> getAllParents() {
        return parentRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<ParentDTO> searchParentsByNom(String nom) {
        return parentRepository.findByNomContainingIgnoreCase(nom)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<ParentDTO> searchParentsByPrenom(String prenom) {
        return parentRepository.findByPrenomContainingIgnoreCase(prenom)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteParent(Long id) {
        Parent parent = parentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Parent non trouvé"));

        if (parent.getEnfants() != null && !parent.getEnfants().isEmpty()) {
            parent.getEnfants().forEach(eleve -> {
                eleve.setParent(null);
            });
            eleveRepository.saveAll(parent.getEnfants());
        }

        parentRepository.delete(parent);
    }

    private ParentDTO mapToDTO(Parent parent) {
        List<EleveDTO> enfantsDTO = null;
        if (parent.getEnfants() != null) {
            enfantsDTO = parent.getEnfants().stream()
                    .map(e -> EleveDTO.builder()
                            .id(e.getId())
                            .nom(e.getNom())
                            .prenom(e.getPrenom())
                            .email(e.getEmail())
                            .classe(e.getClasse() == null ? null : ClasseDTO.builder()
                                    .id(e.getClasse().getId()).nom(e.getClasse().getNom()).build())
                            .photoPath(e.getPhotoPath())
                            .sexe(e.getSexe())
                            .telephone(e.getTelephone())
                            .adresse(e.getAdresse())
                            .ville(e.getVille())
                            .pays(e.getPays())
                            .dateNaissance(e.getDateNaissance())
                            .lieuNaissance(e.getLieuNaissance())
                            .profession(e.getProfession())
                            .matricule(e.getMatricule())
                            .nationalite(e.getNationalite())
                            .eleveCode(e.getEleveCode())
                            .build())
                    .collect(Collectors.toList());
        }

        return ParentDTO.builder()
                .id(parent.getId())
                .nom(parent.getNom())
                .prenom(parent.getPrenom())
                .email(parent.getEmail())
                // Champs hérités de Utilisateur
                .sexe(parent.getSexe())
                .telephone(parent.getTelephone())
                .adresse(parent.getAdresse())
                .ville(parent.getVille())
                .pays(parent.getPays())
                .dateNaissance(parent.getDateNaissance())
                .lieuNaissance(parent.getLieuNaissance())
                .profession(parent.getProfession())
                // Champs spécifiques Parent
                .typeDocumentIdentite(parent.getTypeDocumentIdentite())
                .numeroDocumentIdentite(parent.getNumeroDocumentIdentite())
                .compteBancaireId(parent.getCompteBancaireId())
                .compteBancaireActif(parent.getCompteBancaireActif())
                .dateCreationCompteBancaire(parent.getDateCreationCompteBancaire())
                .compteBancaireNumero(parent.getCompteBancaireNumero())
                .enfants(enfantsDTO)
                .build();
    }
}
