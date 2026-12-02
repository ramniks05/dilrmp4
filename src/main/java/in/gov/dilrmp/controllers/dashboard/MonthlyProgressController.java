package in.gov.dilrmp.controllers.dashboard;

import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.user.Role;
import in.gov.dilrmp.services.administrativeBoundry.DistrictService;
import in.gov.dilrmp.services.dashboard.MonthlyProgressService;
import in.gov.dilrmp.services.user.UserService;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.Month;
import java.util.Map;

@RestController
public class MonthlyProgressController {

    private final MonthlyProgressService monthlyProgressService;
    private final LoogedInUserUtility loogedInUserUtility;
    private final DistrictService districtService;

    public MonthlyProgressController(MonthlyProgressService monthlyProgressService,
                                     LoogedInUserUtility loogedInUserUtility,
                                     DistrictService districtService) {
        this.monthlyProgressService = monthlyProgressService;
        this.loogedInUserUtility = loogedInUserUtility;
        this.districtService = districtService;
    }

    @GetMapping("/state/monthly-progress")
    public ResponseEntity<Map<String, Object>> stateProgress(
            @RequestParam(value = "financialYear", required = false) Integer financialYear,
            @RequestParam(value = "districtId", required = false) Long districtId) {
        UserService user = loogedInUserUtility.getLoggedinUser();
        if (user == null || user.getRole() == null || !Role.USER_ROLE_STATE.equals(user.getRole())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        Long stateId = user.getBoundry().getId();
        String districtName = "All Districts";
        if (districtId != null) {
            District district = districtService.findById(districtId).orElse(null);
            if (district == null || district.getState() == null || !stateId.equals(district.getState().getId())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            districtName = district.getName();
        }
        return ResponseEntity.ok(monthlyProgressService.forState(
                stateId, user.getBoundry().getName(), districtId, districtName, financialYear(financialYear)));
    }

    @GetMapping("/district/monthly-progress")
    public ResponseEntity<Map<String, Object>> districtProgress(
            @RequestParam(value = "financialYear", required = false) Integer financialYear) {
        UserService user = loogedInUserUtility.getLoggedinUser();
        if (user == null || user.getRole() == null || !Role.USER_ROLE_DISTRICT.equals(user.getRole())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        District district = districtService.findById(user.getBoundry().getId()).orElse(null);
        if (district == null || district.getState() == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(monthlyProgressService.forDistrict(
                district.getState().getId(),
                district.getState().getName(),
                district.getId(),
                district.getName(),
                financialYear(financialYear)));
    }

    private static int financialYear(Integer requested) {
        LocalDate today = LocalDate.now();
        int current = today.getMonthValue() >= Month.APRIL.getValue() ? today.getYear() : today.getYear() - 1;
        if (requested == null || requested < 2008 || requested > current + 1) {
            return current;
        }
        return requested;
    }
}
