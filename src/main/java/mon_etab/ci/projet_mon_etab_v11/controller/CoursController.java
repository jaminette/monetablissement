package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.CoursService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cours")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class CoursController {

    private final CoursService coursService;

    @GetMapping("/classe/{classeId}")
    public ResponseEntity<List<CoursDTO>> getCoursByClasse(@PathVariable Long classeId) {
        List<CoursDTO> cours = coursService.getCoursByClasse(classeId);
        return ResponseEntity.ok(cours);
    }

    @GetMapping("/enseignant/{enseignantId}")
    public ResponseEntity<List<CoursDTO>> getCoursByEnseignant(@PathVariable Long enseignantId) {
        List<CoursDTO> cours = coursService.getCoursByEnseignant(enseignantId);
        return ResponseEntity.ok(cours);
    }
}