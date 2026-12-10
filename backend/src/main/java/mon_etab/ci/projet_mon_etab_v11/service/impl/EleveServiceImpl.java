package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional
public class EleveServiceImpl implements EleveService {

    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final ParentRepository parentRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public EleveDTO addEleve(EleveDTO dto) {
        Classe classe = classeRepository.findById(dto.getClasse().getId())
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        Eleve eleve = Eleve.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .photoPath(dto.getPhotoPath())
                .classe(classe)
                // Champs hérités de Utilisateur
                .sexe(dto.getSexe())
                .telephone(dto.getTelephone())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .pays(dto.getPays())
                .dateNaissance(dto.getDateNaissance())
                .lieuNaissance(dto.getLieuNaissance())
                .profession(dto.getProfession())
                // Champs spécifiques Élève
                .matricule(dto.getMatricule())
                .nationalite(dto.getNationalite())
                .eleveCode(dto.getEleveCode())
                .build();

        return mapToDTO(eleveRepository.save(eleve));
    }
    
    @Override
    public EleveDTO addEleveComplet(EleveDTO dto, String motDePasse, Long parentId) {
        Classe classe = null;
        if (dto.getClasse() != null) {
            classe = classeRepository.findById(dto.getClasse().getId())
                    .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        }

        Eleve eleve = Eleve.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .motDePasse(passwordEncoder.encode(motDePasse))
                .role(UserRole.STUDENT)
                .photoPath(dto.getPhotoPath())
                .classe(classe)
                // Champs hérités de Utilisateur
                .sexe(dto.getSexe())
                .telephone(dto.getTelephone())
                .adresse(dto.getAdresse())
                .ville(dto.getVille())
                .pays(dto.getPays())
                .dateNaissance(dto.getDateNaissance())
                .lieuNaissance(dto.getLieuNaissance())
                .profession(dto.getProfession())
                // Champs spécifiques Élève
                .matricule(dto.getMatricule())
                .nationalite(dto.getNationalite())
                .eleveCode(dto.getEleveCode())
                .build();

        // Gérer la relation parent si parentId fourni
        if (parentId != null) {
            var parent = parentRepository.findById(parentId)
                    .orElseThrow(() -> new RuntimeException("Parent non trouvé"));
            eleve.setParent(parent);
        }
        
        return mapToDTO(eleveRepository.save(eleve));
    }

    @Override
    public EleveDTO updateEleve(Long id, EleveDTO dto) {
        Eleve eleve = eleveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));

        eleve.setNom(dto.getNom());
        eleve.setPrenom(dto.getPrenom());
        eleve.setPhotoPath(dto.getPhotoPath());
        eleve.setEmail(dto.getEmail());
        // Champs hérités de Utilisateur
        eleve.setSexe(dto.getSexe());
        eleve.setTelephone(dto.getTelephone());
        eleve.setAdresse(dto.getAdresse());
        eleve.setVille(dto.getVille());
        eleve.setPays(dto.getPays());
        eleve.setDateNaissance(dto.getDateNaissance());
        eleve.setLieuNaissance(dto.getLieuNaissance());
        eleve.setProfession(dto.getProfession());
        // Champs spécifiques Élève
        eleve.setMatricule(dto.getMatricule());
        eleve.setNationalite(dto.getNationalite());
        eleve.setEleveCode(dto.getEleveCode());

        // Champs bancaires (ne pas écraser si null)
        if (dto.getBankAccountId() != null) {
            eleve.setBankAccountId(dto.getBankAccountId());
        }
        if (dto.getBankAccountNumber() != null) {
            eleve.setBankAccountNumber(dto.getBankAccountNumber());
        }

        if (dto.getBankStudentExternalId() != null) {
            eleve.setBankStudentExternalId(dto.getBankStudentExternalId());
        }

        if(dto.getClasse() != null) {
            Classe classe = classeRepository.findById(dto.getClasse().getId())
                    .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
            eleve.setClasse(classe);
        }

        return mapToDTO(eleveRepository.save(eleve));
    }

    @Override
    public void deleteEleve(Long id) {
        eleveRepository.deleteById(id);
    }

    @Override
    public EleveDTO getEleveById(Long id) {
        Eleve eleve = eleveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        return mapToDTO(eleve);
    }

    @Override
    public EleveDTO getEleveByEmail(String email) {
        Eleve eleve = eleveRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        return mapToDTO(eleve);
    }

    @Override
    public List<EleveDTO> getAllEleves() {
        return eleveRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EleveDTO> getElevesByClasse(Long classeId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return eleveRepository.findByClasse(classe)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<EleveDTO> searchElevesByNom(String nom) {
        return eleveRepository.findByNomContainingIgnoreCase(nom)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    // Mapper interne
    @Override
    public EleveDTO mapToDTO(Eleve eleve) {
        return EleveDTO.builder()
                .id(eleve.getId())
                .nom(eleve.getNom())
                .prenom(eleve.getPrenom())
                .email(eleve.getEmail())
                .photoPath(eleve.getPhotoPath())
                // Champs hérités
                .sexe(eleve.getSexe())
                .telephone(eleve.getTelephone())
                .adresse(eleve.getAdresse())
                .ville(eleve.getVille())
                .pays(eleve.getPays())
                .dateNaissance(eleve.getDateNaissance())
                .lieuNaissance(eleve.getLieuNaissance())
                .profession(eleve.getProfession())
                // Champs spécifiques Élève
                .matricule(eleve.getMatricule())
                .nationalite(eleve.getNationalite())
                .eleveCode(eleve.getEleveCode())
                // Champs bancaires
                .bankAccountId(eleve.getBankAccountId())
                .bankAccountNumber(eleve.getBankAccountNumber())
                .bankStudentExternalId(eleve.getBankStudentExternalId())
                .classe(eleve.getClasse() != null ?
                        ClasseDTO.builder()
                                .id(eleve.getClasse().getId())
                                .nom(eleve.getClasse().getNom())
                                .build() : null)
                .build();
    }


    @Override
    public Eleve getEleveEntityByEmail(String email) {
        return eleveRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
    }
}
