package mon_etab.ci.projet_mon_etab_v11.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Application Angular servie sous /app : toute adresse sans extension renvoie sa page d'entrée. */
@Controller
public class SpaController {

    @GetMapping({"/app", "/app/", "/app/{a:[^.]*}", "/app/{a:[^.]*}/{b:[^.]*}", "/app/{a:[^.]*}/{b:[^.]*}/{c:[^.]*}",
            "/app/{a:[^.]*}/{b:[^.]*}/{c:[^.]*}/{d:[^.]*}", "/app/{a:[^.]*}/{b:[^.]*}/{c:[^.]*}/{d:[^.]*}/{e:[^.]*}"})
    public String application() {
        return "forward:/app/index.html";
    }
}
