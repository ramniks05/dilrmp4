package in.gov.dilrmp.controllers.dolr;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * DoLR presentation map: State/UT groups with user-defined legend labels and colours,
 * drawn from the BharatMaps State boundary layer and downloadable as PNG / SVG.
 */
@Controller
@RequestMapping("/dolr/progress-map")
public class ProgressMapController {

    @GetMapping
    public String page() {
        return "pages/dolr/progress-map :: progress-map";
    }
}
