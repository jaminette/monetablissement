package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/dirigeants")
@RequiredArgsConstructor
public class DirigeantController {

    private final DirigeantService dirigeantService;
    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final CoursService coursService;

    // ===== PROFIL DIRIGEANT =====
    @GetMapping("/{dirigeantId}")
    public ResponseEntity<DirigeantDTO> getProfilDirigeant(@PathVariable Long dirigeantId) {
        DirigeantDTO dirigeant = dirigeantService.getDirigeantById(dirigeantId);
        return ResponseEntity.ok(dirigeant);
    }

    // ===== GESTION DU PERSONNEL =====
    
    // Gestion des Enseignants
    @GetMapping("/{dirigeantId}/enseignants")
    public ResponseEntity<List<EnseignantDTO>> getTousLesEnseignants(@PathVariable Long dirigeantId) {
        List<EnseignantDTO> enseignants = enseignantService.getAllEnseignants();
        return ResponseEntity.ok(enseignants);
    }

    @PostMapping("/{dirigeantId}/enseignants")
    public ResponseEntity<EnseignantDTO> creerEnseignant(
            @PathVariable Long dirigeantId,
            @RequestBody EnseignantDTO enseignantDTO) {
        EnseignantDTO enseignant = enseignantService.addEnseignant(enseignantDTO);
        return ResponseEntity.ok(enseignant);
    }

    @PutMapping("/{dirigeantId}/enseignants/{enseignantId}")
    public ResponseEntity<EnseignantDTO> modifierEnseignant(
            @PathVariable Long dirigeantId,
            @PathVariable Long enseignantId,
            @RequestBody EnseignantDTO enseignantDTO) {
        EnseignantDTO enseignant = enseignantService.updateEnseignant(enseignantId, enseignantDTO);
        return ResponseEntity.ok(enseignant);
    }

    @DeleteMapping("/{dirigeantId}/enseignants/{enseignantId}")
    public ResponseEntity<String> supprimerEnseignant(
            @PathVariable Long dirigeantId,
            @PathVariable Long enseignantId) {
        enseignantService.deleteEnseignant(enseignantId);
        return ResponseEntity.ok("Enseignant supprimé avec succès");
    }

    // Gestion des Élèves
    @GetMapping("/{dirigeantId}/eleves")
    public ResponseEntity<List<EleveDTO>> getTousLesEleves(@PathVariable Long dirigeantId) {
        List<EleveDTO> eleves = eleveService.getAllEleves();
        return ResponseEntity.ok(eleves);
    }

    @PostMapping("/{dirigeantId}/eleves")
    public ResponseEntity<EleveDTO> inscrireEleve(
            @PathVariable Long dirigeantId,
            @RequestBody EleveDTO eleveDTO) {
        EleveDTO eleve = eleveService.addEleve(eleveDTO);
        return ResponseEntity.ok(eleve);
    }

    @PutMapping("/{dirigeantId}/eleves/{eleveId}")
    public ResponseEntity<EleveDTO> modifierEleve(
            @PathVariable Long dirigeantId,
            @PathVariable Long eleveId,
            @RequestBody EleveDTO eleveDTO) {
        EleveDTO eleve = eleveService.updateEleve(eleveId, eleveDTO);
        return ResponseEntity.ok(eleve);
    }

    @DeleteMapping("/{dirigeantId}/eleves/{eleveId}")
    public ResponseEntity<String> supprimerEleve(
            @PathVariable Long dirigeantId,
            @PathVariable Long eleveId) {
        eleveService.deleteEleve(eleveId);
        return ResponseEntity.ok("Élève supprimé avec succès");
    }

    // Gestion des Parents
    @GetMapping("/{dirigeantId}/parents")
    public ResponseEntity<List<ParentDTO>> getTousLesParents(@PathVariable Long dirigeantId) {
        List<ParentDTO> parents = parentService.getAllParents();
        return ResponseEntity.ok(parents);
    }

    @PostMapping("/{dirigeantId}/parents")
    public ResponseEntity<ParentDTO> creerParent(
            @PathVariable Long dirigeantId,
            @RequestBody ParentDTO parentDTO) {
        ParentDTO parent = parentService.addParent(parentDTO);
        return ResponseEntity.ok(parent);
    }

    // ===== GESTION DES CLASSES =====
    @GetMapping("/{dirigeantId}/classes")
    public ResponseEntity<List<ClasseDTO>> getToutesLesClasses(@PathVariable Long dirigeantId) {
        List<ClasseDTO> classes = classeService.getAllClasses();
        return ResponseEntity.ok(classes);
    }

    @PostMapping("/{dirigeantId}/classes")
    public ResponseEntity<ClasseDTO> creerClasse(
            @PathVariable Long dirigeantId,
            @RequestBody ClasseDTO classeDTO) {
        ClasseDTO classe = classeService.addClasse(classeDTO);
        return ResponseEntity.ok(classe);
    }
}
