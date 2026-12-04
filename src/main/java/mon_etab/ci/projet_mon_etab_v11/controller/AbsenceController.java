package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.AbsenceDTO;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AbsenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/absences")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AbsenceController {

    private final AbsenceService absenceService;

    @PostMapping
    public ResponseEntity<AbsenceDTO> creerAbsence(@RequestBody AbsenceDTO absenceDTO) {
        AbsenceDTO absence = absenceService.addAbsence(absenceDTO);
        return ResponseEntity.ok(absence);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> supprimerAbsence(@PathVariable Long id) {
        absenceService.deleteAbsence(id);
        return ResponseEntity.ok("Absence supprimée avec succès");
    }

    @GetMapping("/eleve/{eleveId}")
    public ResponseEntity<List<AbsenceDTO>> getAbsencesByEleve(@PathVariable Long eleveId) {
        List<AbsenceDTO> absences = absenceService.getAbsencesByEleve(eleveId);
        return ResponseEntity.ok(absences);
    }
}