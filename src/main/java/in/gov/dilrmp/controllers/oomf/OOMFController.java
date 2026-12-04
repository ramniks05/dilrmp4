package in.gov.dilrmp.controllers.oomf;
import in.gov.dilrmp.models.oomf.OOMFReport;
import in.gov.dilrmp.repositories.oomf.OOMFReportRepository;
import in.gov.dilrmp.services.oomf.OOMFReportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/dolr")
public class OOMFController {
    private static final Logger logger = LoggerFactory.getLogger(OOMFController.class);
    @Autowired
    OOMFReportService oomfReportService;

    @Autowired
    OOMFReportRepository oomfReportRepository;

    @GetMapping("/omf-report")
    public String omfReport(Model model) {
        List<OOMFReport> oomfReport = oomfReportRepository.findAll();

        List<String> distinctFinancialYears = oomfReportService.getFinancialYears();
        List<String> distinctQuarters = oomfReportService.getQuarters();
        OOMFReport oomf=new OOMFReport();

        model.addAttribute("distinctFinancialYears", distinctFinancialYears);
        model.addAttribute("distinctQuarters", distinctQuarters);
        model.addAttribute("oomfReport", oomfReport);
        model.addAttribute("oomf", oomf);
        return "pages/oomfReport/oomf :: oomf-report";
    }

    @PostMapping("/omf-report-filter")
    public ResponseEntity<?> getOmfReportByFilter(@RequestParam String financialYear, @RequestParam String quarter, HttpSession session) {
        try {
            if (financialYear == null || quarter.isEmpty()) {
                return new ResponseEntity<>("Financial Year and Quarter must be provided", HttpStatus.BAD_REQUEST);
            }
            List<OOMFReport> oomfReport=new ArrayList<>();
            if ("ALL".equals(quarter)) {
                oomfReport = oomfReportService.getOOMFReportListByYear(financialYear);
            } else {
                oomfReport = oomfReportService.getOOMFReportListByYearQuarter(financialYear, quarter);
            }

            if (oomfReport.isEmpty()) {
                return new ResponseEntity<>("No found for the given dates", HttpStatus.NOT_FOUND);
            }
            session.setAttribute("oomfReport", oomfReport);
            session.setAttribute("selectedyear", financialYear);
            session.setAttribute("selectedquater", quarter);
            return ResponseEntity.ok(oomfReport);

        } catch (Exception e) {
            logger.error("Error occurred while fetching the OOMF report", e);
            return new ResponseEntity<>("An error occurred while processing your request. Please try again later.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

}


