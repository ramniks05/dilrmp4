package in.gov.dilrmp.controllers.admin;

import in.gov.dilrmp.models.dataEntryModel.StateIgrMisPermissionView;
import in.gov.dilrmp.services.DataEntryForm.StateIgrMisDataEntryPermissionService;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@Controller
@RequestMapping("dolr")
public class StateIgrMisPermissionController {

    private static final Logger logger = LoggerFactory.getLogger(StateIgrMisPermissionController.class);

    @Autowired
    private StateService stateService;

    @Autowired
    private StateIgrMisDataEntryPermissionService permissionService;

    @GetMapping("/state-igr-mis-permissions")
    public String showPermissionForm(Model model) {
        model.addAttribute("states", stateService.findAllOrderByStateName());
        return "pages/admin/district_mis_permission :: district-mis-permission";
    }

    @PostMapping("/state-igr-mis-permissions/load")
    public String loadPermissions(@RequestParam("stateId") Long stateId, Model model) {
        StateIgrMisPermissionView permission = permissionService.getPermissionView(stateId);
        model.addAttribute("permission", permission);
        model.addAttribute("allowLogs", permissionService.getAllowLogs(stateId));
        model.addAttribute("selectedStateId", stateId);
        return "pages/admin/state_igr_mis_permission :: state-igr-permission-options";
    }

    @PostMapping("/state-igr-mis-permissions/save")
    public ResponseEntity<Map<String, String>> savePermissions(
            @RequestParam("stateId") Long stateId,
            @RequestParam(value = "stateMisAllowDecrease", required = false) Boolean stateMisAllowDecrease,
            @RequestParam(value = "igrMisAllowDecrease", required = false) Boolean igrMisAllowDecrease) {
        if (stateId == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Please select a state before granting or revoking permissions."
            ));
        }
        try {
            permissionService.savePermissions(
                    stateId,
                    Boolean.TRUE.equals(stateMisAllowDecrease),
                    Boolean.TRUE.equals(igrMisAllowDecrease));
            logger.info("State and IGR MIS entry permissions saved for state ID: {}", stateId);
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "State MIS and IGR MIS data entry permissions saved successfully. "
                            + "Existing MIS data was not changed. "
                            + "Increase & Decrease permission is valid for 24 hours only, after which it reverts to Increase Only."
            ));
        } catch (IllegalArgumentException e) {
            logger.warn("Invalid state while saving State/IGR MIS permissions: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Please select a valid state."
            ));
        } catch (Exception e) {
            logger.error("Failed to save State/IGR MIS permissions for state ID: {}", stateId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "status", "error",
                    "message", "Failed to save permissions. Please try again."
            ));
        }
    }
}
