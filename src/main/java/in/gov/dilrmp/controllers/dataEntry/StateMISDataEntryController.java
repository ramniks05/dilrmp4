package in.gov.dilrmp.controllers.dataEntry;

import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionStatus;
import in.gov.dilrmp.models.dataEntryModel.StateMISDataEntry;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import in.gov.dilrmp.services.DataEntryForm.StateIgrMisDataEntryPermissionService;
import in.gov.dilrmp.services.DataEntryForm.StateMISDataEntryService;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;



@Controller
@RequestMapping("state")
public class StateMISDataEntryController {

    @Autowired
    private StateMISDataEntryService stateMISDataEntryService;
    @Autowired
    LoogedInUserUtility loogedInUserUtility;
    @Autowired
    StateRepositry stateRepositry;
    @Autowired
    private StateIgrMisDataEntryPermissionService permissionService;

    @GetMapping("/state-mis-data/form")
    public String showStateForm(Model model) {
        Long stateId = null;

        try {
            stateId = loogedInUserUtility.getLoggedinUser().getBoundry().getId();
            StateMISDataEntry stateMISDataEntry = stateMISDataEntryService.getStateMISDataEntryByStateId(stateId);
            if (stateMISDataEntry == null) {
                stateMISDataEntry = new StateMISDataEntry();
            }
            model.addAttribute("stateMISDataEntry", stateMISDataEntry);
            addPermissionAttributes(model, stateId);

            return "pages/state/state_mis_data_entry_form::state-mis-data";

        }catch (Exception e) {
            Logger logger = LoggerFactory.getLogger(getClass());
            logger.error("Error occurred while fetching selectable ranking report data", e);

            return "pages/error/error-page::error-page";
        }
    }

    @PostMapping("/state-mis-data/save")
    public ResponseEntity<String> saveStateMISData(@ModelAttribute("stateMISDataEntry") StateMISDataEntry stateMISDataEntry) {
        try {

            String message = stateMISDataEntryService.save(stateMISDataEntry);

            if ("success".equals(message)) {
                return ResponseEntity.ok("State MIS Data Saved successfully!.");
            } else if ("success-increase-only".equals(message)) {
                return ResponseEntity.ok("State MIS Data Saved successfully. Decrease is not permitted for question numbers [14] and [15]; those values were left unchanged.");
            } else {

                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Something went wrong. Please try again.");
            }
        } catch (Exception e) {

            // Return an internal server error response
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Something went wrong. Please try again or contact technical support for MIS.");
        }
    }

    private void addPermissionAttributes(Model model, Long stateId) {
        DistrictMISPermissionStatus permissionStatus = permissionService.getStateMisPermissionStatus(stateId);
        model.addAttribute("allowDecrease", permissionStatus.isAllowDecrease());
        model.addAttribute("increaseOnlyPolicyActive", stateId != null && !permissionStatus.isAllowDecrease());
        model.addAttribute("decreaseAllowedUntilDisplay", permissionStatus.getDecreaseAllowedUntilDisplay());
        model.addAttribute("decreaseAllowedUntilEpoch", permissionStatus.getDecreaseAllowedUntil() != null
                ? permissionStatus.getDecreaseAllowedUntil()
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                : 0);
        model.addAttribute("showPermissionExpiredAlert", permissionStatus.isPermissionJustExpired());
        model.addAttribute("showPermissionAllowedAlert", stateId != null && permissionStatus.isAllowDecrease());
    }
}
