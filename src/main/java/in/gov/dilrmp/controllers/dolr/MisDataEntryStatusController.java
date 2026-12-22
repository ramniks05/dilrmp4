package in.gov.dilrmp.controllers.dolr;

import in.gov.dilrmp.services.dolr.MisDataEntryStatusService;
import in.gov.dilrmp.services.dolr.MisDataEntryStatusService.DecreaseDistrict;
import in.gov.dilrmp.services.dolr.MisDataEntryStatusService.DecreaseState;
import in.gov.dilrmp.services.dolr.MisDataEntryStatusService.Report;
import in.gov.dilrmp.utils.MisDecreasePdfExporter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/dolr")
public class MisDataEntryStatusController {

    @Autowired
    private MisDataEntryStatusService misDataEntryStatusService;

    @GetMapping("/mis-data-entry-status")
    public String hub(Model model) {
        if (!allowed()) {
            model.addAttribute("accessDenied", true);
            return "pages/dolr/mis-data-entry-status :: mis-status";
        }
        model.addAttribute("view", "hub");
        model.addAttribute("decreaseCount", misDataEntryStatusService.statesWithDecrease().size());
        return "pages/dolr/mis-data-entry-status :: mis-status";
    }

    @GetMapping("/mis-data-entry-status/decreases")
    public String decreases(@RequestParam(name = "fromDate", required = false) String fromDateText,
                            @RequestParam(name = "stateId", required = false) String stateIdText,
                            Model model) {
        if (!allowed()) {
            model.addAttribute("accessDenied", true);
            return "pages/dolr/mis-data-entry-status :: mis-status";
        }
        Long stateId = parseId(stateIdText);
        DecreaseSelection selection = selectDecreases(stateId, fromDateText);
        stateId = selection.selected == null ? null : selection.selected.getStateId();
        boolean dateSelected = selection.start != null;
        LocalDate start = selection.start;
        LocalDate today = selection.today;
        List<DecreaseState> states = selection.allStates;
        List<DecreaseState> statesInRange = selection.statesInRange;
        DecreaseState selected = selection.selected;
        List<DecreaseDistrict> dateDistricts = selected == null
                ? new ArrayList<DecreaseDistrict>()
                : selected.getDistricts();
        DateTimeFormatter display = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        model.addAttribute("view", "decreases");
        model.addAttribute("decreaseStates", statesInRange);
        model.addAttribute("decreaseCount", dateSelected ? statesInRange.size() : states.size());
        model.addAttribute("selectedStateId", stateId);
        model.addAttribute("selectedDecrease", selected);
        model.addAttribute("dateDistricts", dateDistricts);
        model.addAttribute("dateSelected", dateSelected);
        model.addAttribute("fromDate", start == null ? "" : start.toString());
        model.addAttribute("toDate", today.toString());
        model.addAttribute("fromDateDisplay", start == null ? "" : start.format(display));
        model.addAttribute("toDateDisplay", today.format(display));
        return "pages/dolr/mis-data-entry-status :: mis-status";
    }

    @GetMapping("/mis-data-entry-status/decreases/pdf")
    public void decreasesPdf(@RequestParam(name = "fromDate", required = false) String fromDateText,
                             @RequestParam(name = "stateId", required = false) String stateIdText,
                             HttpServletResponse response) throws IOException {
        if (!allowed()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        DecreaseSelection selection = selectDecreases(parseId(stateIdText), fromDateText);
        if (selection.start == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        MisDecreasePdfExporter.write(response, selection.selected, selection.start, selection.today);
    }

    private DecreaseSelection selectDecreases(Long stateId, String fromDateText) {
        LocalDate start = parseFromDate(fromDateText);
        LocalDate today = LocalDate.now();
        if (start != null && start.isAfter(today)) {
            start = today;
        }
        List<DecreaseState> states = misDataEntryStatusService.statesWithDecrease();
        List<DecreaseState> statesInRange = new ArrayList<DecreaseState>();
        DecreaseState selected = null;
        if (start != null) {
            for (DecreaseState state : states) {
                DecreaseState copy = misDataEntryStatusService.filterByDate(state, start, today);
                if (copy.getQuestionCount() > 0) {
                    statesInRange.add(copy);
                    if (stateId != null && state.getStateId().equals(stateId)) {
                        selected = copy;
                    }
                }
            }
        }
        DecreaseSelection selection = new DecreaseSelection();
        selection.start = start;
        selection.today = today;
        selection.allStates = states;
        selection.statesInRange = statesInRange;
        selection.selected = selected;
        return selection;
    }

    private static final class DecreaseSelection {
        private LocalDate start;
        private LocalDate today;
        private List<DecreaseState> allStates;
        private List<DecreaseState> statesInRange;
        private DecreaseState selected;
    }

    private static Long parseId(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /**
     * One start date. The browser sends yyyy-MM-dd. Also accepts 10/20/2026.
     * The report end date is always today.
     */
    private static LocalDate parseFromDate(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (java.time.format.DateTimeParseException ignored) {
            // try the other patterns below
        }
        String[] patterns = {"M/d/yyyy", "MM/dd/yyyy", "d-M-yyyy", "dd-MM-yyyy", "d/M/yyyy"};
        for (String pattern : patterns) {
            try {
                return LocalDate.parse(text, DateTimeFormatter.ofPattern(pattern));
            } catch (java.time.format.DateTimeParseException ignored) {
                // next pattern
            }
        }
        return null;
    }

    @GetMapping("/mis-data-entry-status/state")
    public String state(@RequestParam(name = "stateId", required = false) Long stateId, Model model) {
        if (!allowed()) {
            model.addAttribute("accessDenied", true);
            return "pages/dolr/mis-data-entry-status :: mis-status";
        }
        model.addAttribute("view", "state");
        model.addAttribute("states", misDataEntryStatusService.states());
        model.addAttribute("selectedStateId", stateId);
        Report report = misDataEntryStatusService.stateReport(stateId);
        model.addAttribute("report", report);
        return "pages/dolr/mis-data-entry-status :: mis-status";
    }

    @GetMapping("/mis-data-entry-status/igr")
    public String igr(@RequestParam(name = "stateId", required = false) Long stateId, Model model) {
        if (!allowed()) {
            model.addAttribute("accessDenied", true);
            return "pages/dolr/mis-data-entry-status :: mis-status";
        }
        model.addAttribute("view", "igr");
        model.addAttribute("states", misDataEntryStatusService.states());
        model.addAttribute("selectedStateId", stateId);
        Report report = misDataEntryStatusService.igrReport(stateId);
        model.addAttribute("report", report);
        return "pages/dolr/mis-data-entry-status :: mis-status";
    }

    @GetMapping("/mis-data-entry-status/district")
    public String district(@RequestParam(name = "stateId", required = false) Long stateId,
                           @RequestParam(name = "districtId", required = false) Long districtId,
                           Model model) {
        if (!allowed()) {
            model.addAttribute("accessDenied", true);
            return "pages/dolr/mis-data-entry-status :: mis-status";
        }
        model.addAttribute("view", "district");
        model.addAttribute("states", misDataEntryStatusService.states());
        model.addAttribute("districts", misDataEntryStatusService.districts(stateId));
        Report report = misDataEntryStatusService.districtReport(stateId, districtId);
        if (districtId != null && (report.getDistrictName() == null || report.getDistrictName().isEmpty())) {
            districtId = null;
        }
        model.addAttribute("selectedStateId", stateId);
        model.addAttribute("selectedDistrictId", districtId);
        model.addAttribute("report", report);
        return "pages/dolr/mis-data-entry-status :: mis-status";
    }

    private boolean allowed() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String role = authority.getAuthority();
            if ("ROLE_DOLR".equals(role) || "ROLE_ADMIN".equals(role)) {
                return true;
            }
        }
        return false;
    }
}
