package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereClasseService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matiere-classe")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MatiereClasseController {

    private final MatiereClasseService matiereClasseService;

    @PostMapping
    public ResponseEntity<MatiereClasseDTO> addMatiereClasse(@RequestBody MatiereClasseDTO dto) {
        MatiereClasseDTO result = matiereClasseService.addMatiereClasse(dto);
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<MatiereClasseDTO> updateMatiereClasse(@PathVariable Long id, @RequestBody MatiereClasseDTO dto) {
        MatiereClasseDTO result = matiereClasseService.updateMatiereClasse(id, dto);
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMatiereClasse(@PathVariable Long id) {
        matiereClasseService.deleteMatiereClasse(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatiereClasseDTO> getMatiereClasseById(@PathVariable Long id) {
        MatiereClasseDTO result = matiereClasseService.getMatiereClasseById(id);
        return ResponseEntity.ok(result);
    }

    @GetMapping
    public ResponseEntity<List<MatiereClasseDTO>> getAllMatiereClasses() {
        List<MatiereClasseDTO> result = matiereClasseService.getAllMatiereClasses();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/matiere/{matiereId}/classe/{classeId}")
    public ResponseEntity<MatiereClasseDTO> getMatiereClasseByMatiereAndClasse(
            @PathVariable Long matiereId, @PathVariable Long classeId) {
        MatiereClasseDTO result = matiereClasseService.getMatiereClasseByMatiereAndClasse(matiereId, classeId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/classe/{classeId}")
    public ResponseEntity<List<MatiereClasseDTO>> getMatieresByClasse(@PathVariable Long classeId) {
        List<MatiereClasseDTO> result = matiereClasseService.getMatieresByClasse(classeId);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/matiere/{matiereId}")
    public ResponseEntity<List<MatiereClasseDTO>> getClassesByMatiere(@PathVariable Long matiereId) {
        List<MatiereClasseDTO> result = matiereClasseService.getClassesByMatiere(matiereId);
        return ResponseEntity.ok(result);
    }

    @PutMapping("/coefficient")
    public ResponseEntity<Void> definirCoefficient(
            @RequestParam Long matiereId, 
            @RequestParam Long classeId, 
            @RequestParam Double coefficient) {
        matiereClasseService.definirCoefficient(matiereId, classeId, coefficient);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/coefficient")
    public ResponseEntity<Double> getCoefficientMatiereClasse(
            @RequestParam Long matiereId, 
            @RequestParam Long classeId) {
        Double coefficient = matiereClasseService.getCoefficientMatiereClasse(matiereId, classeId);
        return ResponseEntity.ok(coefficient);
    }

    @GetMapping("/existe")
    public ResponseEntity<Boolean> isMatiereEnseigneeEnClasse(
            @RequestParam Long matiereId, 
            @RequestParam Long classeId) {
        boolean exists = matiereClasseService.isMatiereEnseigneeEnClasse(matiereId, classeId);
        return ResponseEntity.ok(exists);
    }

    @GetMapping("/classe/{classeId}/principales")
    public ResponseEntity<List<MatiereClasseDTO>> getMatieresPrincipales(@PathVariable Long classeId) {
        List<MatiereClasseDTO> result = matiereClasseService.getMatieresPrincipales(classeId);
        return ResponseEntity.ok(result);
    }
}