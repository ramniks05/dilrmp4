package in.gov.dilrmp.controllers.survey;

import in.gov.dilrmp.models.survey.SurveySanctionRelease;
import in.gov.dilrmp.services.survey.SurveySanctionReleaseService;
import in.gov.dilrmp.services.survey.SurveySanctionReleaseService.SurveySanctionForm;
import in.gov.dilrmp.services.survey.SurveySanctionReleaseService.SurveySanctionRow;
import in.gov.dilrmp.utils.SurveySanctionReleasePdfExporter;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/surveyfin/sanction-release")
public class SurveySanctionReleaseController {

    private static final Logger logger = LoggerFactory.getLogger(SurveySanctionReleaseController.class);

    private final SurveySanctionReleaseService service;

    public SurveySanctionReleaseController(SurveySanctionReleaseService service) {
        this.service = service;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("states", service.states());
        model.addAttribute("componentName", SurveySanctionRelease.COMPONENT_NAME);
        model.addAttribute("period", SurveySanctionRelease.PERIOD);
        return "pages/survey/survey_sanction_release :: page";
    }

    @GetMapping("/districts")
    public String districts(@RequestParam(value = "stateId", required = false) String stateId, Model model) {
        Long state = longOrNull(stateId);
        if (state == null) {
            model.addAttribute("showTable", false);
            return "pages/survey/survey_sanction_release :: table";
        }
        try {
            model.addAttribute("showTable", true);
            model.addAttribute("entry", service.load(state));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("showTable", false);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "pages/survey/survey_sanction_release :: table";
    }

    @GetMapping("/pdf")
    public void downloadPdf(@RequestParam("stateId") Long stateId, HttpServletResponse response) throws IOException {
        try {
            SurveySanctionForm form = service.load(stateId);
            if (form.getRows() == null || form.getRows().isEmpty()) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "No districts are available for this State/UT.");
                return;
            }
            SurveySanctionReleasePdfExporter.writePdf(response, form);
        } catch (IllegalArgumentException ex) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (Exception ex) {
            logger.error("Failed to download Survey/Resurvey sanction PDF", ex);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to download the PDF.");
            }
        }
    }

    @PostMapping("/save")
    public ResponseEntity<Map<String, Object>> save(@RequestBody Map<String, Object> payload) {
        Map<String, Object> response = new LinkedHashMap<>();
        try {
            SurveySanctionRow row = service.save(
                    Long.valueOf(payload.get("stateId").toString()),
                    Long.valueOf(payload.get("districtId").toString()),
                    text(payload.get("fundSanctioned")),
                    text(payload.get("areaSqKm")),
                    text(payload.get("areaCancelled")),
                    text(payload.get("amountCancelled")));
            response.put("status", "success");
            response.put("message", "Sanction and Release saved for " + row.getDistrictName() + ".");
            response.put("revisedSanctionedFund", row.getRevisedSanctionedFund().toPlainString());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException ex) {
            response.put("status", "error");
            response.put("message", ex.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception ex) {
            logger.error("Failed to save Survey/Resurvey sanction and release", ex);
            response.put("status", "error");
            response.put("message", "Failed to save Sanction and Release. Please try again.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private Long longOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return Long.valueOf(raw.trim());
    }
}
