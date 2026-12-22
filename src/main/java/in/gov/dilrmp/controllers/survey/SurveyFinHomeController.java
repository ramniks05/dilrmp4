package in.gov.dilrmp.controllers.survey;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SurveyFinHomeController {

    @GetMapping("/surveyfin")
    public String home() {
        return "pages/survey/surveyfin_home";
    }
}
