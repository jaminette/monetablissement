package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.UtilisateurDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.UtilisateurService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UtilisateurServiceImpl implements UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;

    @Override
    public UtilisateurDTO getUtilisateurById(Long id) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));
        return mapToDTO(utilisateur);
    }

    @Override
    public UtilisateurDTO getUtilisateurByEmail(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));
        return mapToDTO(utilisateur);
    }

    @Override
    public List<UtilisateurDTO> getAllUtilisateurs() {
        return utilisateurRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /* @Override
    public UtilisateurDTO saveUtilisateur(UtilisateurDTO dto) {
        Utilisateur utilisateur = Utilisateur.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .motDePasse(dto.getMotDePasse())
                .role(dto.getRole())
                .build();

        return mapToDTO(utilisateurRepository.save(utilisateur));
    } */
    @Override
    public UtilisateurDTO saveUtilisateur(UtilisateurDTO dto) {
        Utilisateur utilisateur;

        switch (dto.getRole()) {
            case STUDENT -> {
                utilisateur = Eleve.builder()
                        .nom(dto.getNom())
                        .prenom(dto.getPrenom())
                        .email(dto.getEmail())
                        .motDePasse(dto.getMotDePasse())
                        .role(dto.getRole())
                        .photoPath(dto.getPhotoPath())
                        .build();
            }
            case PARENT -> {
                utilisateur = Parent.builder()
                        .nom(dto.getNom())
                        .prenom(dto.getPrenom())
                        .email(dto.getEmail())
                        .motDePasse(dto.getMotDePasse())
                        .role(dto.getRole())
                        .build();
            }
            case TEACHER -> {
                utilisateur = Enseignant.builder()
                        .nom(dto.getNom())
                        .prenom(dto.getPrenom())
                        .email(dto.getEmail())
                        .motDePasse(dto.getMotDePasse())
                        .role(dto.getRole())
                        .build();
            }
            case ADMIN -> {
                utilisateur = Dirigeant.builder()
                        .nom(dto.getNom())
                        .prenom(dto.getPrenom())
                        .email(dto.getEmail())
                        .motDePasse(dto.getMotDePasse())
                        .role(dto.getRole())
                        .build();
            }
            default -> throw new RuntimeException("Rôle non supporté");
        }

        return mapToDTO(utilisateurRepository.save(utilisateur));
    }


    @Override
    public void deleteUtilisateur(Long id) {
        utilisateurRepository.deleteById(id);
    }

    // Mapping générique Utilisateur -> DTO
    private UtilisateurDTO mapToDTO(Utilisateur utilisateur) {
        return UtilisateurDTO.builder()
                .id(utilisateur.getId())
                .nom(utilisateur.getNom())
                .prenom(utilisateur.getPrenom())
                .email(utilisateur.getEmail())
                .role(utilisateur.getRole())
                .build();
    }
}
