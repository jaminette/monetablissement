package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.RendezVousDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.RendezVousService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rendez-vous")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class RendezVousController {

    private final RendezVousService rendezVousService;

    @PostMapping
    public ResponseEntity<RendezVousDTO> creerRendezVous(@RequestBody RendezVousDTO rendezVousDTO) {
        RendezVousDTO rendezVous = rendezVousService.addRendezVous(rendezVousDTO);
        return ResponseEntity.ok(rendezVous);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> supprimerRendezVous(@PathVariable Long id) {
        rendezVousService.deleteRendezVous(id);
        return ResponseEntity.ok("Rendez-vous supprimé avec succès");
    }

    @GetMapping("/parent/{parentId}")
    public ResponseEntity<List<RendezVousDTO>> getRendezVousByParent(@PathVariable Long parentId) {
        List<RendezVousDTO> rendezVous = rendezVousService.getRendezVousByParent(parentId);
        return ResponseEntity.ok(rendezVous);
    }

    @GetMapping("/enseignant/{enseignantId}")
    public ResponseEntity<List<RendezVousDTO>> getRendezVousByEnseignant(@PathVariable Long enseignantId) {
        List<RendezVousDTO> rendezVous = rendezVousService.getRendezVousByEnseignant(enseignantId);
        return ResponseEntity.ok(rendezVous);
    }
}