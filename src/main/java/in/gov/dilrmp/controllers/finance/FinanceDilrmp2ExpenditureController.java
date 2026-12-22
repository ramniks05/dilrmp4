package in.gov.dilrmp.controllers.finance;

import in.gov.dilrmp.services.finance.FinanceDilrmp2ExpenditureService;
import in.gov.dilrmp.services.finance.FinanceDilrmp2ExpenditureService.FinanceDilrmp2Form;
import in.gov.dilrmp.utils.FinanceDilrmp2ExpenditurePdfExporter;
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
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/finance")
public class FinanceDilrmp2ExpenditureController {

    private static final Logger logger = LoggerFactory.getLogger(FinanceDilrmp2ExpenditureController.class);

    private final FinanceDilrmp2ExpenditureService service;

    public FinanceDilrmp2ExpenditureController(FinanceDilrmp2ExpenditureService service) {
        this.service = service;
    }

    @GetMapping("/dilrmp-2-expenditure")
    public String page(Model model) {
        model.addAttribute("componentTypes", service.getComponentTypes());
        return "pages/finance/dilrmp2_expenditure :: page";
    }

    @GetMapping("/dilrmp-2-expenditure/scope")
    public String scope(@RequestParam(value = "typeId", required = false) String typeId, Model model) {
        Long type = longOrNull(typeId);
        model.addAttribute("typeSelected", false);
        if (type != null) {
            try {
                service.financeExpenditureType(type);
                model.addAttribute("typeSelected", true);
                model.addAttribute("states", service.getStates());
            } catch (IllegalArgumentException ex) {
                model.addAttribute("errorMessage", ex.getMessage());
            }
        }
        return "pages/finance/dilrmp2_expenditure :: scope";
    }

    @GetMapping("/dilrmp-2-expenditure/form")
    public String form(@RequestParam(value = "typeId", required = false) String typeId,
                       @RequestParam(value = "stateId", required = false) String stateId,
                       Model model) {
        Long type = longOrNull(typeId);
        Long state = longOrNull(stateId);
        if (type == null || state == null) {
            model.addAttribute("showForm", false);
            return "pages/finance/dilrmp2_expenditure :: form";
        }
        try {
            model.addAttribute("showForm", true);
            model.addAttribute("entry", service.load(type, state));
        } catch (IllegalArgumentException ex) {
            model.addAttribute("showForm", false);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return "pages/finance/dilrmp2_expenditure :: form";
    }

    @GetMapping("/dilrmp-2-expenditure/pdf")
    public void downloadPdf(@RequestParam("typeId") Long typeId,
                            @RequestParam("stateId") Long stateId,
                            HttpServletResponse response) throws IOException {
        try {
            FinanceDilrmp2Form form = service.load(typeId, stateId);
            if (form.getRows() == null || form.getRows().isEmpty()) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Add components before downloading the PDF.");
                return;
            }
            FinanceDilrmp2ExpenditurePdfExporter.writePdf(response, form);
        } catch (IllegalArgumentException ex) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (Exception ex) {
            logger.error("Failed to download DILRMP 2.0 finance expenditure PDF", ex);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to download the PDF.");
            }
        }
    }

    @GetMapping("/dilrmp-2-expenditure/installments")
    public ResponseEntity<?> installments(@RequestParam("typeId") Long typeId,
                                          @RequestParam("stateId") Long stateId,
                                          @RequestParam("componentId") Long componentId) {
        try {
            return ResponseEntity.ok(service.installments(typeId, stateId, componentId));
        } catch (IllegalArgumentException ex) {
            return errorBody(ex.getMessage(), HttpStatus.BAD_REQUEST);
        }
    }

    @PostMapping("/dilrmp-2-expenditure/installments")
    public ResponseEntity<?> saveInstallment(@RequestBody Map<String, Object> payload) {
        try {
            String id = text(payload.get("id")).trim();
            return ResponseEntity.ok(service.saveInstallment(
                    Long.valueOf(payload.get("typeId").toString()),
                    Long.valueOf(payload.get("stateId").toString()),
                    Long.valueOf(payload.get("componentId").toString()),
                    id.isEmpty() ? null : Long.valueOf(id),
                    parseReleaseDate(payload.get("releaseDate")),
                    text(payload.get("fundReleased")),
                    text(payload.get("componentFundReleased"))));
        } catch (IllegalArgumentException ex) {
            return errorBody(ex.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception ex) {
            logger.error("Failed to save finance expenditure installment", ex);
            return errorBody("Failed to save the installment. Please try again.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/dilrmp-2-expenditure/installments/delete")
    public ResponseEntity<?> deleteInstallment(@RequestBody Map<String, Object> payload) {
        try {
            return ResponseEntity.ok(service.deleteInstallment(
                    Long.valueOf(payload.get("typeId").toString()),
                    Long.valueOf(payload.get("stateId").toString()),
                    Long.valueOf(payload.get("componentId").toString()),
                    Long.valueOf(text(payload.get("id")).trim())));
        } catch (IllegalArgumentException ex) {
            return errorBody(ex.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception ex) {
            logger.error("Failed to delete finance expenditure installment", ex);
            return errorBody("Failed to delete the installment. Please try again.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/dilrmp-2-expenditure/component")
    public ResponseEntity<Map<String, String>> saveComponent(@RequestBody Map<String, Object> payload) {
        Map<String, String> response = new LinkedHashMap<>();
        try {
            service.saveComponent(
                    Long.valueOf(payload.get("typeId").toString()),
                    Long.valueOf(payload.get("stateId").toString()),
                    Long.valueOf(payload.get("componentId").toString()),
                    text(payload.get("fundSanctioned")),
                    text(payload.get("amountCancelled")),
                    text(payload.get("fundReleased")));
            response.put("status", "success");
            response.put("message", "Component saved.");
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException ex) {
            response.put("status", "error");
            response.put("message", ex.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception ex) {
            logger.error("Failed to save finance expenditure component", ex);
            response.put("status", "error");
            response.put("message", "Failed to save the component. Please try again.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PostMapping("/dilrmp-2-expenditure/save")
    public ResponseEntity<Map<String, String>> save(@RequestBody Map<String, Object> payload) {
        Map<String, String> response = new LinkedHashMap<>();
        try {
            Long typeId = Long.valueOf(payload.get("typeId").toString());
            Long stateId = Long.valueOf(payload.get("stateId").toString());
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> rows = (List<Map<String, Object>>) payload.get("rows");
            service.save(typeId, stateId, rows);
            response.put("status", "success");
            response.put("message", "Sanction and Release saved for the selected State/UT.");
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException ex) {
            response.put("status", "error");
            response.put("message", ex.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception ex) {
            logger.error("Failed to save DILRMP 2.0 finance expenditure", ex);
            response.put("status", "error");
            response.put("message", "Failed to save Sanction and Release. Please try again.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    private LocalDate parseReleaseDate(Object raw) {
        if (raw == null || raw.toString().trim().isEmpty()) {
            throw new IllegalArgumentException("Release Date is mandatory.");
        }
        try {
            return LocalDate.parse(raw.toString().trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Release Date is not a valid date.");
        }
    }

    private ResponseEntity<Map<String, String>> errorBody(String message, HttpStatus status) {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("status", "error");
        response.put("message", message);
        return ResponseEntity.status(status).body(response);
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
