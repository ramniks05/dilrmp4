package in.gov.dilrmp.controllers.dataEntry;



import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionStatus;
import in.gov.dilrmp.models.dataEntryModel.StateRegistrationSystem;
import in.gov.dilrmp.services.DataEntryForm.IgrMISDataEntryService;
import in.gov.dilrmp.services.DataEntryForm.StateIgrMisDataEntryPermissionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("igr")
public class StateRegistrationSystemController {

    @Autowired
    IgrMISDataEntryService igrMISDataEntryService;
    @Autowired
    private StateIgrMisDataEntryPermissionService permissionService;


    @GetMapping("/igr-mis-data/form")
    public String showIGRForm(Model model) {
        try {
            Long effectiveStateId = igrMISDataEntryService.resolveLoggedInStateId();

            if (effectiveStateId == null) {
                throw new IllegalStateException("No state ID found for the logged-in user.");
            }
            StateRegistrationSystem igrMISDataEntry = igrMISDataEntryService.getStateRegistrationSystemByStateId(effectiveStateId);
            if (igrMISDataEntry == null) {
                igrMISDataEntry = new StateRegistrationSystem();
            }
            model.addAttribute("igrMISDataEntry", igrMISDataEntry);
            addPermissionAttributes(model, effectiveStateId);

            return "pages/igr/igr_mis_data_entry_form::igr-mis-data";

        } catch (Exception e) {
            Logger logger = LoggerFactory.getLogger(getClass());
            logger.error("Error occurred while fetching selectable ranking report data", e);

            return "pages/error/error-page::error-page";
        }
    }


    @PostMapping("/igr-mis-data/save")
    public ResponseEntity<String> saveIGRMISData(@ModelAttribute StateRegistrationSystem stateRegistrationSystem,
                                                      RedirectAttributes redirectAttributes) {
        try {

            String message= igrMISDataEntryService.save(stateRegistrationSystem);

            if ("success".equals(message)) {
                return ResponseEntity.ok(" IGR MIS Data Saved successfully!.");
            } else if ("success-increase-only".equals(message)) {
                return ResponseEntity.ok("IGR MIS Data Saved successfully. Decrease is not permitted for the number of SROs in the State, SROs using online registration, and SROs integrated with Land Records; those values were left unchanged.");
            } else {

                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Something went wrong. Please try again.");
            }
        } catch (Exception e) {

            // Return an internal server error response
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Something went wrong. Please try again or contact technical support for MIS.");
        }
    }

    private void addPermissionAttributes(Model model, Long stateId) {
        DistrictMISPermissionStatus permissionStatus = permissionService.getIgrMisPermissionStatus(stateId);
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
