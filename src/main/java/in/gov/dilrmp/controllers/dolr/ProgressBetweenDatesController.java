package in.gov.dilrmp.controllers.dolr;

import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService;
import in.gov.dilrmp.services.dolr.ProgressBetweenDatesService.Report;
import in.gov.dilrmp.utils.ProgressBetweenDatesExporter;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.time.LocalDate;

@Controller
@RequestMapping("/dolr")
public class ProgressBetweenDatesController {

    private static final Logger logger = LoggerFactory.getLogger(ProgressBetweenDatesController.class);

    @Autowired
    private ProgressBetweenDatesService progressBetweenDatesService;

    @GetMapping("/progress-between-dates")
    public String showReport(@RequestParam(name = "fromDate", required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                             @RequestParam(name = "toDate", required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                             @RequestParam(name = "component", required = false) String component,
                             @RequestParam(name = "stateId", required = false) Long stateId,
                             @RequestParam(name = "districtId", required = false) Long districtId,
                             Model model) {
        Report report = progressBetweenDatesService.build(fromDate, toDate, component, stateId, districtId);
        model.addAttribute("report", report);
        model.addAttribute("components", progressBetweenDatesService.components());
        model.addAttribute("states", progressBetweenDatesService.states());
        model.addAttribute("districts", progressBetweenDatesService.districts(report.stateId));
        return "pages/dolr/progress-between-dates :: progress-between-dates";
    }

    @GetMapping("/progress-between-dates/pdf")
    public void downloadPdf(@RequestParam(name = "fromDate", required = false)
                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                            @RequestParam(name = "toDate", required = false)
                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                            @RequestParam(name = "component", required = false) String component,
                            @RequestParam(name = "stateId", required = false) Long stateId,
                            @RequestParam(name = "districtId", required = false) Long districtId,
                            HttpServletResponse response) throws IOException {
        try {
            ProgressBetweenDatesExporter.writePdf(response,
                    progressBetweenDatesService.build(fromDate, toDate, component, stateId, districtId));
        } catch (IOException e) {
            logger.error("Progress between dates PDF failed ({} to {}, state {}, district {})",
                    fromDate, toDate, stateId, districtId, e);
            throw e;
        }
    }
}
