package in.gov.dilrmp.controllers.admin;

import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionRow;
import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import in.gov.dilrmp.models.dataEntryModel.StateIgrMisPermissionView;
import in.gov.dilrmp.services.DataEntryForm.DistrictMISDataEntryPermissionService;
import in.gov.dilrmp.services.DataEntryForm.MisPermissionAuditLogService;
import in.gov.dilrmp.services.DataEntryForm.StateIgrMisDataEntryPermissionService;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import in.gov.dilrmp.utils.MisPermissionAuditLogExporter;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("dolr")
public class DistrictMISPermissionController {

    private static final Logger logger = LoggerFactory.getLogger(DistrictMISPermissionController.class);

    @Autowired
    private StateService stateService;

    @Autowired
    private DistrictMISDataEntryPermissionService permissionService;

    @Autowired
    private StateIgrMisDataEntryPermissionService stateIgrPermissionService;

    @Autowired
    private MisPermissionAuditLogService auditLogService;

    @GetMapping("/district-mis-permissions")
    public String showPermissionForm(Model model) {
        model.addAttribute("states", stateService.findAllOrderByStateName());
        return "pages/admin/district_mis_permission :: district-mis-permission";
    }

    @GetMapping("/permission-audit-log")
    public String showAuditLogPage(Model model) {
        model.addAttribute("states", stateService.findAllOrderByStateName());
        return "pages/admin/district_mis_permission :: permission-audit-page";
    }

    @PostMapping("/district-mis-permissions/load")
    public String loadDistrictPermissions(@RequestParam("stateId") Long stateId, Model model) {
        List<DistrictMISPermissionRow> districtRows = permissionService.getPermissionRowsForState(stateId);
        boolean allAllowDecrease = !districtRows.isEmpty()
                && districtRows.stream().allMatch(DistrictMISPermissionRow::isAllFieldsAllowed);
        long allowedDistrictCount = districtRows.stream().filter(DistrictMISPermissionRow::isAllowDecrease).count();
        model.addAttribute("districtRows", districtRows);
        model.addAttribute("districtMisComponents", in.gov.dilrmp.models.dataEntryModel.DistrictMisComponent.all());
        model.addAttribute("districtMisFieldsByComponent",
                in.gov.dilrmp.models.dataEntryModel.DistrictMisRestrictedField.visibleByComponent());
        model.addAttribute("restrictedFieldCount",
                in.gov.dilrmp.models.dataEntryModel.DistrictMisRestrictedField.visible().size());
        model.addAttribute("selectedStateId", stateId);
        model.addAttribute("allAllowDecrease", allAllowDecrease);
        model.addAttribute("allowedDistrictCount", allowedDistrictCount);
        model.addAttribute("totalDistrictCount", districtRows.size());
        addStateIgrPermission(stateId, model);
        return "pages/admin/district_mis_permission :: district-permission-list";
    }

    @PostMapping("/district-mis-permissions/save")
    public ResponseEntity<Map<String, String>> savePermissions(
            @RequestParam("stateId") Long stateId,
            @RequestParam(value = "fieldPermissions", required = false) List<String> fieldPermissions) {
        try {
            permissionService.savePermissionsForState(stateId, fieldPermissions);
            logger.info("District MIS permissions saved for state ID: {}", stateId);
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "District MIS data entry permissions saved successfully. "
                            + "Increase & Decrease permission is valid for 24 hours only, after which districts revert to Increase Only."
            ));
        } catch (Exception e) {
            logger.error("Failed to save district MIS permissions for state ID: {}", stateId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "status", "error",
                    "message", "Failed to save permissions. Please try again."
            ));
        }
    }

    private void addStateIgrPermission(Long stateId, Model model) {
        try {
            StateIgrMisPermissionView permission = stateIgrPermissionService.getPermissionView(stateId);
            model.addAttribute("permission", permission);
        } catch (IllegalArgumentException e) {
            logger.warn("State not found while loading State/IGR MIS permissions for state ID: {}", stateId);
            model.addAttribute("permission", null);
        }
    }

    @GetMapping("/district-mis-permissions/audit")
    public String loadAuditLog(@RequestParam(value = "stateId", required = false) String stateId,
                               @RequestParam(value = "q", required = false) String query,
                               @RequestParam(value = "fromDate", required = false) String fromDate,
                               @RequestParam(value = "toDate", required = false) String toDate,
                               Model model) {
        model.addAttribute("auditLogs", auditLogService.search(stateId, query, fromDate, toDate));
        return "pages/admin/district_mis_permission :: permission-audit-results";
    }

    @GetMapping("/district-mis-permissions/audit/excel")
    public void downloadAuditExcel(@RequestParam(value = "stateId", required = false) String stateId,
                                    @RequestParam(value = "q", required = false) String query,
                                    @RequestParam(value = "fromDate", required = false) String fromDate,
                                    @RequestParam(value = "toDate", required = false) String toDate,
                                    HttpServletResponse response) throws IOException {
        List<MisPermissionAuditLog> rows = auditLogService.search(stateId, query, fromDate, toDate);
        MisPermissionAuditLogExporter.writeExcel(response, rows);
    }

    @GetMapping("/district-mis-permissions/audit/pdf")
    public void downloadAuditPdf(@RequestParam(value = "stateId", required = false) String stateId,
                                  @RequestParam(value = "q", required = false) String query,
                                  @RequestParam(value = "fromDate", required = false) String fromDate,
                                  @RequestParam(value = "toDate", required = false) String toDate,
                                  HttpServletResponse response) throws IOException {
        List<MisPermissionAuditLog> rows = auditLogService.search(stateId, query, fromDate, toDate);
        MisPermissionAuditLogExporter.writePdf(response, rows);
    }
}
