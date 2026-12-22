package in.gov.dilrmp.controllers.consolidated;

import in.gov.dilrmp.models.administrativeBoundry.AdministrativeBoundry;
import in.gov.dilrmp.models.profile.StateProfileWordEntry;
import in.gov.dilrmp.models.reportDTO.profile.StateProfileWordInput;
import in.gov.dilrmp.models.cna.CnaBankBalanceReport;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import in.gov.dilrmp.services.cna.CnaBankBalanceReportService;
import in.gov.dilrmp.services.physicalProgressServices.StateProfileWordEntryService;
import in.gov.dilrmp.services.physicalProgressServices.StateProfileWordService;
import in.gov.dilrmp.services.physicalProgressServices.StateReportsAsOnDateService;
import in.gov.dilrmp.services.physicalProgressServices.StateReportsAsOnDateService.Component;
import in.gov.dilrmp.services.user.UserService;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping({"/dolr/state-profile-word", "/state/state-profile-word"})
public class StateProfileWordController {

    private static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String PAGE = "pages/consolidatedReports/state-profile-word";

    @Autowired
    StateService stateService;
    @Autowired
    StateProfileWordService stateProfileWordService;
    @Autowired
    StateProfileWordEntryService stateProfileWordEntryService;
    @Autowired
    StateReportsAsOnDateService stateReportsAsOnDateService;
    @Autowired
    CnaBankBalanceReportService cnaBankBalanceReportService;

    private static final DateTimeFormatter PFMS_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    @Autowired
    LoogedInUserUtility loogedInUserUtility;

    @GetMapping
    public String form(HttpServletRequest request, Model model) {
        shell(request, model);
        if (stateLogin(request)) {
            Long stateId = loggedInStateId();
            if (stateId == null) {
                model.addAttribute("error", "This login is not linked to a State/UT.");
            } else {
                openProfile(model, stateId, LocalDate.now());
            }
        }
        return PAGE + "::state-profile-word";
    }

    @PostMapping("/load")
    public String load(HttpServletRequest request,
                       @RequestParam(value = "stateId", required = false) Long stateId,
                       @RequestParam(value = "asOnDate", required = false) String asOnDate, Model model) {
        model.addAttribute("basePath", basePath(request));
        stateId = resolveStateId(request, stateId);
        if (stateId == null || stateId <= 0) {
            model.addAttribute("error", "Please select a State/UT.");
            return PAGE + "::profileBody";
        }
        openProfile(model, stateId, parse(asOnDate));
        return PAGE + "::profileBody";
    }

    @PostMapping("/save")
    public String save(HttpServletRequest request, @ModelAttribute StateProfileWordInput input,
                       Principal principal, Model model) {
        model.addAttribute("basePath", basePath(request));
        input.setStateId(resolveStateId(request, input.getStateId()));
        if (input.getStateId() == null || input.getStateId() <= 0) {
            model.addAttribute("error", "Please select a State/UT.");
            return PAGE + "::profileBody";
        }
        input.setAsOnDate(clampDate(input.getAsOnDate()));
        StateProfileWordEntry entry = stateProfileWordEntryService.save(input, principal == null ? null : principal.getName());
        model.addAttribute("message", "Profile saved. You can edit it again at any time.");
        fillBody(model, input, entry);
        return PAGE + "::profileBody";
    }

    @PostMapping("/download")
    public void download(HttpServletRequest request, @ModelAttribute StateProfileWordInput input,
                         HttpServletResponse response) throws IOException {
        input.setStateId(resolveStateId(request, input.getStateId()));
        if (input.getStateId() == null || input.getStateId() <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Select a State/UT.");
            return;
        }
        input.setAsOnDate(clampDate(input.getAsOnDate()));

        byte[] file = stateProfileWordService.build(input);
        String fileName = "State_Profile_" + stateProfileWordService.stateName(input.getStateId()).trim().replaceAll("[^A-Za-z0-9]+", "_")
                + "_" + input.getAsOnDate().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) + ".docx";
        response.setContentType(DOCX);
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''"
                + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        response.setContentLength(file.length);
        response.getOutputStream().write(file);
        response.flushBuffer();
    }

    private void shell(HttpServletRequest request, Model model) {
        LocalDate today = LocalDate.now();
        boolean stateLogin = stateLogin(request);
        model.addAttribute("asOnDate", today);
        model.addAttribute("minDate", stateReportsAsOnDateService.getFirstAvailableDate(Component.CLR));
        model.addAttribute("maxDate", today);
        model.addAttribute("basePath", basePath(request));
        model.addAttribute("fixedState", stateLogin);
        if (stateLogin) {
            AdministrativeBoundry state = loggedInState();
            model.addAttribute("fixedStateId", state == null ? null : state.getId());
            model.addAttribute("fixedStateName", state == null ? "" : state.getName());
        } else {
            model.addAttribute("stateList", stateService.findAllOrderByStateName());
        }
    }

    private void openProfile(Model model, Long stateId, LocalDate date) {
        date = clampDate(date);
        Optional<StateProfileWordEntry> saved = stateProfileWordEntryService.find(stateId, date);
        StateProfileWordEntry source = saved.orElse(null);
        if (source == null) {
            source = stateProfileWordEntryService.latest(stateId).orElse(null);
            if (source != null) {
                model.addAttribute("prefilledFrom", source.getAsOnDate());
            }
        }
        StateProfileWordInput input = stateProfileWordEntryService.toInput(source, stateId, date);
        if (!saved.isPresent()) {
            input.setUnspentFunds(null);
            input.setUnspentAsPerPfmsDate(null);
        }
        fillBody(model, input, saved.orElse(null));
    }

    /** State login may save only its own State/UT. DoLR keeps the state chosen on the form. */
    private Long resolveStateId(HttpServletRequest request, Long requested) {
        if (!stateLogin(request)) {
            return requested;
        }
        return loggedInStateId();
    }

    private Long loggedInStateId() {
        AdministrativeBoundry state = loggedInState();
        return state == null ? null : state.getId();
    }

    private AdministrativeBoundry loggedInState() {
        UserService user = loogedInUserUtility.getLoggedinUser();
        return user == null ? null : user.getBoundry();
    }

    private static boolean stateLogin(HttpServletRequest request) {
        String path = request.getServletPath();
        return path != null && path.startsWith("/state/state-profile-word");
    }

    private static String basePath(HttpServletRequest request) {
        return stateLogin(request) ? "/state/state-profile-word" : "/dolr/state-profile-word";
    }

    private void fillBody(Model model, StateProfileWordInput input, StateProfileWordEntry entry) {
        model.addAttribute("input", input);
        model.addAttribute("entry", entry);
        model.addAttribute("locked", false);
        model.addAttribute("cnaUnspentLocked", applyCnaUnspent(input));
        StateProfileWordService.MisData mis = stateProfileWordService.misData(input.getStateId(), input.getAsOnDate());
        Map<String, String[]> entered = input.ulbDetailsByName();
        List<String[]> ulbRows = new ArrayList<>();
        for (String[] ulb : mis.getUlbs()) {
            String[] d = entered.getOrDefault(ulb[0], new String[]{"", "", ""});
            ulbRows.add(new String[]{ulb[0], ulb[1], d[0], d[1], d[2]});
        }
        model.addAttribute("mis", mis);
        model.addAttribute("ulbRows", ulbRows);
    }

    private boolean applyCnaUnspent(StateProfileWordInput input) {
        if (input == null || input.getStateId() == null) {
            return false;
        }
        Optional<CnaBankBalanceReport> report = cnaBankBalanceReportService.findForStateAsOn(input.getStateId(), input.getAsOnDate());
        if (!report.isPresent() || report.get().getBankBalance() == null || report.get().getAsOnDate() == null) {
            return false;
        }
        input.setUnspentFunds(plainCrore(report.get().getBankBalance()));
        input.setUnspentAsPerPfmsDate(report.get().getAsOnDate().format(PFMS_DATE));
        return true;
    }

    private static String plainCrore(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }

    private LocalDate clampDate(LocalDate date) {
        LocalDate today = LocalDate.now();
        LocalDate minDate = stateReportsAsOnDateService.getFirstAvailableDate(Component.CLR);
        if (date == null || date.isAfter(today)) {
            return today;
        }
        return minDate != null && date.isBefore(minDate) ? minDate : date;
    }

    private static LocalDate parse(String iso) {
        try {
            return iso == null || iso.isBlank() ? null : LocalDate.parse(iso.trim());
        } catch (RuntimeException e) {
            return null;
        }
    }
}
