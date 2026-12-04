package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matieres")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MatiereController {

    private final MatiereService matiereService;

    @PostMapping
    public ResponseEntity<MatiereDTO> addMatiere(@RequestBody MatiereDTO dto) {
        MatiereDTO result = matiereService.addMatiere(dto);
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<MatiereDTO> updateMatiere(@PathVariable Long id, @RequestBody MatiereDTO dto) {
        MatiereDTO result = matiereService.updateMatiere(id, dto);
        return ResponseEntity.ok(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMatiere(@PathVariable Long id) {
        matiereService.deleteMatiere(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatiereDTO> getMatiereById(@PathVariable Long id) {
        MatiereDTO result = matiereService.getMatiereById(id);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/nom/{nom}")
    public ResponseEntity<MatiereDTO> getMatiereByNom(@PathVariable String nom) {
        MatiereDTO result = matiereService.getMatiereByNom(nom);
        return ResponseEntity.ok(result);
    }

    @GetMapping
    public ResponseEntity<List<MatiereDTO>> getAllMatieres() {
        List<MatiereDTO> result = matiereService.getAllMatieres();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/search")
    public ResponseEntity<List<MatiereDTO>> searchMatieresByNom(@RequestParam String nom) {
        List<MatiereDTO> result = matiereService.searchMatieresByNom(nom);
        return ResponseEntity.ok(result);
    }
}