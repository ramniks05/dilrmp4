package in.gov.dilrmp.controllers.Login;



import in.gov.dilrmp.OnlineVisitor.OnlineVisitorCounter;
import in.gov.dilrmp.models.admin.FlashMessage;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dashboard.DashBordDTO;
import in.gov.dilrmp.models.reportDTO.legacy.DistrictLegacyDigitizationReport;
import in.gov.dilrmp.models.reportDTO.legacy.LegacyDigitizationReport;
import in.gov.dilrmp.models.reportDTO.legacyRevenue.DistrictLegacyRevenueReport;
import in.gov.dilrmp.models.reportDTO.legacyRevenue.LegacyRevenueReport;
import in.gov.dilrmp.models.reportDTO.sroModernization.DistrictSroModernizationReport;
import in.gov.dilrmp.models.reportDTO.sroModernization.SroModernizationReport;
import in.gov.dilrmp.models.dataEntryModel.StateRegistrationSystem;

import in.gov.dilrmp.models.naksha.CapacityBuilding;

import in.gov.dilrmp.models.user.Role;
import in.gov.dilrmp.models.user.User;

import in.gov.dilrmp.services.DataEntryForm.IgrMISDataEntryService;
import in.gov.dilrmp.services.administrativeBoundry.VisitorCounterService;
import in.gov.dilrmp.services.naksha.CapacityBuildingService;
import in.gov.dilrmp.services.naksha.GroundTruthingDetailService;
import in.gov.dilrmp.services.naksha.NakshaMISDataService;
import in.gov.dilrmp.services.adminService.MessageService;
import in.gov.dilrmp.services.administrativeBoundry.DistrictService;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import in.gov.dilrmp.services.dashboard.DashBoardDistrictService;
import in.gov.dilrmp.services.dashboard.DashBoardService;
import in.gov.dilrmp.services.dashboard.DashBoardStateService;
import in.gov.dilrmp.services.physicalProgressServices.LegacyDigitizationReportService;
import in.gov.dilrmp.services.physicalProgressServices.LegacyRevenueReportService;
import in.gov.dilrmp.services.physicalProgressServices.SroModernizationReportService;
import in.gov.dilrmp.services.naksha.ULBMasterService;
import in.gov.dilrmp.services.site.SiteContentService;
import in.gov.dilrmp.services.user.UserService;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import in.gov.dilrmp.utils.SecurityUtils;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;


@Controller
public class HomePageController {

    private static String token;
    @Autowired
    DashBoardService dashBoardService;
    @Autowired
    DashBoardStateService dashBoardStateService;
    @Autowired
    LegacyDigitizationReportService legacyDigitizationReportService;
    @Autowired
    LegacyRevenueReportService legacyRevenueReportService;
    @Autowired
    SroModernizationReportService sroModernizationReportService;
    @Autowired
    DashBoardDistrictService dashBoardDistrictService;

    @Autowired
    IgrMISDataEntryService igrMISDataEntryService;

    @Autowired
    LoogedInUserUtility loogedInUserUtility;
    @Autowired
    private MessageService messageService;
    @Autowired
    DistrictService districtService;
    @Autowired
    StateService stateService;

    @Autowired
    private NakshaMISDataService nakshaMISDataService;

    @Autowired
    private CapacityBuildingService buildingService;
    @Autowired
    private ULBMasterService ulbMasterService;
    @Autowired
    private GroundTruthingDetailService groundTruthingDetailService;
    @Autowired
    private VisitorCounterService visitorCounterService;
    @Autowired
    private  OnlineVisitorCounter onlineVisitorCounter;
    @Autowired
    private SiteContentService siteContentService;



    @GetMapping("/")
    public String homePage(Model model, @RequestParam(name = "error", required = false) String error,HttpServletRequest request, HttpServletResponse response,HttpSession session) {
        token = SecurityUtils.generateOneTimeToken();
/*
        DashBordDTO nationalDashBordDTOList = dashBoardService.getNationalDashBoardData();
        model.addAttribute("nationalDashBordDTOList",nationalDashBordDTOList);
        List<DashBordDTO> stateDashboardDataList = dashBoardStateService.getStateDashBoardDataByStateIds();
        stateDashboardDataList.sort(Comparator.comparing(DashBordDTO::getName));

        List<DashBordDTO> filteredStateDashboardListTop =dashBoardStateService.filterStatesByTopPercent(stateDashboardDataList);
        model.addAttribute("top5States", filteredStateDashboardListTop);
        List<DashBordDTO> filteredStateDashboardListBottom =dashBoardStateService.filterStatesByBottomPercent(stateDashboardDataList);
        model.addAttribute("bottom5State",filteredStateDashboardListBottom);*/

/*
        model.addAttribute("totalVisitorsFormatted", totalVisitorsFormatted);*/



// Count only once per browser session




        addPublicSiteContent(model);
        return "pages/site/home";
    }

    @GetMapping("/dashboard")
    public String nationalDashboard() {
        return "pages/site/home-preview";
    }

    @GetMapping("/mis")
    public String misHome() {
        String roleHome = roleHomePath();
        if (roleHome != null) {
            return "redirect:/" + roleHome;
        }
        return "redirect:/loginPage";
    }

    private void addPublicSiteContent(Model model) {
        model.addAttribute("homeBanners", siteContentService.activeBanners());
        model.addAttribute("ministryLinks", siteContentService.activeMinistryLinks());
        model.addAttribute("whatsNewItems", siteContentService.activeWhatsNew());
        model.addAttribute("homeAnnouncements", siteContentService.activeAnnouncements());
    }

    private String roleHomePath() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        try {
            UserService userService = loogedInUserUtility.getLoggedinUser();
            String roleName = userService.getRole();
            if (Role.USER_ROLE_STATE.equals(roleName)) {
                return "state";
            }
            if (Role.USER_ROLE_ULB.equals(roleName)) {
                return "ulb";
            }
            if (Role.USER_ROLE_STATEULB.equals(roleName)) {
                return "ulb/naksha-home";
            }
            if (Role.USER_ROLE_GD.equals(roleName)) {
                return "ulb/naksha-mis-venderdata/form";
            }
            if (Role.USER_ROLE_DISTRICT.equals(roleName)) {
                return "district";
            }
            if (Role.USER_ROLE_FINANCE.equals(roleName)) {
                return "finance";
            }
            if (Role.USER_ROLE_SURVEY_FIN.equals(roleName)) {
                return "surveyfin";
            }
            if (Role.USER_ROLE_ADC.equals(roleName)) {
                return "adc";
            }
            if (Role.USER_ROLE_DOLR.equals(roleName) || Role.USER_ROLE_ADMIN.equals(roleName)) {
                return "dolr";
            }
            if (Role.USER_ROLE_IGR.equals(roleName)) {
                return "igr";
            }
            if (Role.USER_ROLE_SGO.equals(roleName)) {
                return "sgo/monitor";
            }
        } catch (Exception ignored) {
        }
        return null;
    }


    @GetMapping("/getDashboardData")
    public ResponseEntity<?> getDashboardData(HttpServletRequest request, HttpServletResponse response, HttpSession session) {

        // Fetch national dashboard data
        DashBordDTO nationalDashBordDTOList = dashBoardService.getNationalDashBoardData();

        // Fetch state dashboard data
        List<DashBordDTO> stateDashboardDataList = dashBoardStateService.getStateDashBoardDataByStateIds();
        stateDashboardDataList.sort(Comparator.comparing(DashBordDTO::getName));

        // Filter top and bottom 5 states by percentage
        List<DashBordDTO> filteredStateDashboardListTop = dashBoardStateService.getTop5StatesByPercent(stateDashboardDataList);
        session.setAttribute("top5State",filteredStateDashboardListTop);
        List<DashBordDTO> filteredStateDashboardListBottom = dashBoardStateService.getBottom5StatesByPercent(stateDashboardDataList);
        session.setAttribute("bottom5State",filteredStateDashboardListBottom);
        // Prepare response data
        Map<String, Object> responseMap = new HashMap<>();
        responseMap.put("nationalDashBordDTOList", nationalDashBordDTOList);
        responseMap.put("top5States", filteredStateDashboardListTop);
        responseMap.put("bottom5States", filteredStateDashboardListBottom);

        // Add additional dashboard data
        responseMap.put("revenueCourtsComputerized", nationalDashBordDTOList.getRevenueCourtsComputerized());
        responseMap.put("totalRevenueCourtsPercent", nationalDashBordDTOList.getTotalRevenueCourtsPercent());
        responseMap.put("villagesWith100PercentRorLinkedAadhaar", nationalDashBordDTOList.getVillagesWith100PercentRorLinkedAadhaar());
        responseMap.put("villagesWith100PercentRorLinkedAadhaarPercent", nationalDashBordDTOList.getVillagesWith100PercentRorLinkedAadhaarPercent());
        responseMap.put("totalSro", nationalDashBordDTOList.getTotalSro());
        responseMap.put("sroComputerizedPercent", nationalDashBordDTOList.getSroComputerizedPercent());
        responseMap.put("stateDashboardDataList", stateDashboardDataList);
        session.setAttribute("stateDashboardDataList",stateDashboardDataList);


        // Return the response entity with the dashboard data
        return ResponseEntity.ok(responseMap);
    }
  /*  @GetMapping("/loginPage")
    public ModelAndView loginPage( @RequestParam(name = "error", required = false) String error,HttpServletRequest request) {

            ModelAndView m = new ModelAndView();
             m.setViewName("pages/userprofile/login");
            return m;
    }*/
  @GetMapping("/loginPage")
  public ModelAndView loginPage(Model model, @RequestParam(name = "error", required = false) String error, HttpServletRequest request) {
      //token = SecurityUtils.generateOneTimeToken();
      token ="633eca23d39973d68da8af63962fba9ac2f9aa19920920e9977387d2851b3bdf";
      ModelAndView m = new ModelAndView();
      m.addObject("token",token);
      m.setViewName("pages/userprofile/login");
      return m;
  }
    public static String getOneTimeToken(){
        token ="633eca23d39973d68da8af63962fba9ac2f9aa19920920e9977387d2851b3bdf";
        return token;
    }
    @GetMapping("/state")
    public String loginState(Model model, HttpServletRequest request) {
        UserService userService = loogedInUserUtility.getLoggedinUser();
        Long stateId = userService.getBoundry().getId();
        LocalDate currentDate = LocalDate.now();

        List<String> flashMessages = new ArrayList<>();

        // 1. Global (All State/UTs) message
        FlashMessage globalMessage = messageService.findByStateNull();
        if (isValidMessage(globalMessage, currentDate)) {
            flashMessages.add(globalMessage.getMessage());
        }

        // 2. State-specific message
        FlashMessage stateMessage = messageService.findByStateId(stateId);
        if (isValidMessage(stateMessage, currentDate)) {
            flashMessages.add(stateMessage.getMessage());
        }

        // Add all messages to the model
        if (!flashMessages.isEmpty()) {
            model.addAttribute("flashMessages", flashMessages);
        }

        List<DashBordDTO> stateDashboardDataList = dashBoardStateService.getStateDashBoardDataByStateIds();
        model.addAttribute("stateDashboardDataList", stateDashboardDataList);
        addStateNewComponents(stateId, model);

        return "pages/state/state_home";
    }

    private void addStateNewComponents(Long stateId, Model model) {
        LegacyDigitizationReport legacyReport = null;
        LegacyRevenueReport revenueReport = null;
        SroModernizationReport sroModernReport = null;
        if (stateId != null) {
            try {
                List<LegacyDigitizationReport> legacy = legacyDigitizationReportService.getByStateId(stateId.intValue());
                if (!legacy.isEmpty()) {
                    legacyReport = legacy.get(0);
                }
                List<LegacyRevenueReport> revenue = legacyRevenueReportService.getStateListForDistrictPage(stateId);
                if (!revenue.isEmpty()) {
                    revenueReport = revenue.get(0);
                }
                List<SroModernizationReport> sro = sroModernizationReportService.getByStateId(stateId.intValue());
                if (!sro.isEmpty()) {
                    sroModernReport = sro.get(0);
                }
            } catch (RuntimeException ignored) {
                legacyReport = null;
                revenueReport = null;
                sroModernReport = null;
            }
        }
        model.addAttribute("legacyReport", legacyReport);
        model.addAttribute("revenueReport", revenueReport);
        model.addAttribute("sroModernReport", sroModernReport);
    }

    private void addDistrictNewComponents(Long stateId, Long districtId, Model model) {
        DistrictLegacyDigitizationReport legacyReport = null;
        DistrictLegacyRevenueReport revenueReport = null;
        DistrictSroModernizationReport sroModernReport = null;
        if (stateId != null && districtId != null) {
            try {
                legacyReport = legacyDigitizationReportService.getDistrictListByStateId(stateId).stream()
                        .filter(row -> districtId.equals(row.getDistrictId()))
                        .findFirst()
                        .orElse(null);
                revenueReport = legacyRevenueReportService.getDistrictListByStateId(stateId).stream()
                        .filter(row -> districtId.equals(row.getDistrictId()))
                        .findFirst()
                        .orElse(null);
                sroModernReport = sroModernizationReportService.getDistrictListByStateId(stateId).stream()
                        .filter(row -> districtId.equals(row.getDistrictId()))
                        .findFirst()
                        .orElse(null);
            } catch (RuntimeException ignored) {
                legacyReport = null;
                revenueReport = null;
                sroModernReport = null;
            }
        }
        model.addAttribute("legacyReport", legacyReport);
        model.addAttribute("revenueReport", revenueReport);
        model.addAttribute("sroModernReport", sroModernReport);
    }

    private boolean isValidMessage(FlashMessage message, LocalDate today) {
        return message != null &&
                message.getStartDate() != null &&
                message.getEndDate() != null &&
                !today.isBefore(message.getStartDate()) &&
                !today.isAfter(message.getEndDate());
    }

    @GetMapping("/district")
    public String loginDistrict(Model model,HttpServletRequest request) {
        UserService userService=loogedInUserUtility.getLoggedinUser();
        if (userService == null || !Role.USER_ROLE_DISTRICT.equals(userService.getRole())) {
            return "redirect:/loginPage";
        }
        var loggedDistrict = districtService.findById(userService.getBoundry().getId()).get();
        Long stateId = loggedDistrict.getState().getId();

        LocalDate currentDate = LocalDate.now();

        List<String> flashMessages = new ArrayList<>();

        // 1. Global (All State/UTs) message
        FlashMessage globalMessage = messageService.findByStateNull();
        if (isValidMessage(globalMessage, currentDate)) {
            flashMessages.add(globalMessage.getMessage());
        }

        // 2. State-specific message
        FlashMessage stateMessage = messageService.findByStateId(stateId);
        if (isValidMessage(stateMessage, currentDate)) {
            flashMessages.add(stateMessage.getMessage());
        }

        // Add all messages to the model
        if (!flashMessages.isEmpty()) {
            model.addAttribute("flashMessages", flashMessages);
        }

        List<DashBordDTO> districtdashBoardList = dashBoardDistrictService.getDistrictDashBoardDataByLgdCode();
        model.addAttribute("districtdashBoardList",districtdashBoardList);
        addDistrictNewComponents(stateId, userService.getBoundry().getId(), model);
        return "pages/district/district_home";
    }

    @GetMapping("/adc")
    public String loginAdc(Model model,HttpServletRequest request) {

        LocalDate currentDate = LocalDate.now();

        List<String> flashMessages = new ArrayList<>();


        FlashMessage globalMessage = messageService.findByStateNull();
        if (isValidMessage(globalMessage, currentDate)) {
            flashMessages.add(globalMessage.getMessage());
        }


        if (!flashMessages.isEmpty()) {
            model.addAttribute("flashMessages", flashMessages);
        }

        List<DashBordDTO> districtdashBoardList =
                dashBoardDistrictService.getDistrictDashBoardDataByLgdCode();
        int totalDistrict = districtdashBoardList != null ? districtdashBoardList.size() : 0;
        int totalTehsil = 0;
        int totalVillage = 0;
        int totalVillagesComputerizationCompleted = 0;
        int totalDigitizedMapsFmbTippans = 0;
        int totalVillagesMap1Generated = 0;
        int totalSroComputerized = 0;
        int totalMrrCompleted = 0;
        int totalVillagesWithUlipn = 0;

        for (DashBordDTO dto : districtdashBoardList) {

            if (dto.getTotalTehsil() != null)
                totalTehsil += dto.getTotalTehsil();

            if (dto.getTotalVillage() != null)
                totalVillage += dto.getTotalVillage();

            if (dto.getVillagesComputerizationCompleted() != null)
                totalVillagesComputerizationCompleted += dto.getVillagesComputerizationCompleted();

            if (dto.getTotalDigitizedMapsFmbTippans() != null)
                totalDigitizedMapsFmbTippans += dto.getTotalDigitizedMapsFmbTippans();

            if (dto.getVillagesMap1Generated() != null)
                totalVillagesMap1Generated += dto.getVillagesMap1Generated();

            if (dto.getSroComputerized() != null)
                totalSroComputerized += dto.getSroComputerized();

            if (dto.getMrrCompleted() != null)
                totalMrrCompleted += dto.getMrrCompleted();

            if (dto.getVillagesWithUlipn() != null)
                totalVillagesWithUlipn += dto.getVillagesWithUlipn();
        }

        model.addAttribute("districtdashBoardList", districtdashBoardList);
        model.addAttribute("totalDistrict", totalDistrict);
        model.addAttribute("totalTehsil", totalTehsil);
        model.addAttribute("totalVillage", totalVillage);
        model.addAttribute("totalVillagesComputerizationCompleted", totalVillagesComputerizationCompleted);
        model.addAttribute("totalDigitizedMapsFmbTippans", totalDigitizedMapsFmbTippans);
        model.addAttribute("totalVillagesMap1Generated", totalVillagesMap1Generated);
        model.addAttribute("totalSroComputerized", totalSroComputerized);
        model.addAttribute("totalMrrCompleted", totalMrrCompleted);
        model.addAttribute("totalVillagesWithUlipn", totalVillagesWithUlipn);

        return "pages/district/adc_home";
    }


    @CrossOrigin(origins = "http://10.1.43.55:80", maxAge = 3600)


    @GetMapping("/dolr")
    public String loginDoLR(Model model) {
        model.addAttribute("stateList", stateService.findAllOrderByStateName());
        return "pages/dolr/dolr_home";
    }


    @GetMapping("/getDolrDashboardData")
    public ResponseEntity<?> getDolrDashboardData(HttpServletRequest request, HttpServletResponse response, HttpSession session) {
        try {
            // Fetch national dashboard data
            DashBordDTO nationalDashBordDTOList = dashBoardService.getNationalDashBoardData();

            // Prepare response data
            Map<String, Object> responseMap = new HashMap<>();
            responseMap.put("totalDistrict", nationalDashBordDTOList.getTotalDistrict());
            responseMap.put("totalTehsil", nationalDashBordDTOList.getTotalTehsil());
            responseMap.put("totalVillage", nationalDashBordDTOList.getTotalVillage());
            responseMap.put("villagesComputerizationCompleted", nationalDashBordDTOList.getVillagesComputerizationCompleted());
            responseMap.put("totalDigitizedMapsFmbTippans", nationalDashBordDTOList.getTotalDigitizedMapsFmbTippans());
            responseMap.put("mrrCompleted", nationalDashBordDTOList.getMrrCompleted());
            responseMap.put("villagesDroneFlyingCompleted", nationalDashBordDTOList.getVillagesDroneFlyingCompleted());
            responseMap.put("villagesFinalPromulgationDone", nationalDashBordDTOList.getVillagesFinalPromulgationDone());
            responseMap.put("revenueCourtsComputerized", nationalDashBordDTOList.getRevenueCourtsComputerized());
            responseMap.put("villagesWith100PercentRorLinkedAadhaar", nationalDashBordDTOList.getVillagesWith100PercentRorLinkedAadhaar());
            responseMap.put("totalSro", nationalDashBordDTOList.getTotalSro());
            responseMap.put("sroComputerized", nationalDashBordDTOList.getSroComputerized());
            responseMap.put("villagesWithUlipn", nationalDashBordDTOList.getVillagesWithUlipn());
            responseMap.put("villagesComputerizationCompletedPercent", nationalDashBordDTOList.getVillagesComputerizationCompletedPercent());
            responseMap.put("digitizedMapsFmbTippansPercent", nationalDashBordDTOList.getDigitizedMapsFmbTippansPercent());
            responseMap.put("mrrCompletedOutOfTotalSanctionedPercentforDashboaerd", nationalDashBordDTOList.getMrrCompletedOutOfTotalSanctionedPercentforDashboaerd());
            responseMap.put("surveyCompletedVillagePercent", nationalDashBordDTOList.getSurveyCompletedVillagePercent());
            responseMap.put("totalRevenueCourtsPercent", nationalDashBordDTOList.getTotalRevenueCourtsPercent());
            responseMap.put("villagesWith100PercentRorLinkedAadhaarPercent", nationalDashBordDTOList.getVillagesWith100PercentRorLinkedAadhaarPercent());
            responseMap.put("sroComputerizedPercent", nationalDashBordDTOList.getSroComputerizedPercent());
            responseMap.put("villagesWithUlipnPercent", nationalDashBordDTOList.getVillagesWithUlipnPercent());

            // Return the response entity with the dashboard data
            return ResponseEntity.ok(responseMap);
        } catch (Exception e) {
            // Log the error and return an appropriate response
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error fetching dashboard data.");
        }
    }

    @GetMapping("/igr")
    public String igr(Model model,HttpServletRequest request) {
        Long  stateId = loogedInUserUtility.getLoggedinUser().getIgr().getState().getId();

        LocalDate currentDate = LocalDate.now();

        List<String> flashMessages = new ArrayList<>();

        // 1. Global (All State/UTs) message
        FlashMessage globalMessage = messageService.findByStateNull();
        if (isValidMessage(globalMessage, currentDate)) {
            flashMessages.add(globalMessage.getMessage());
        }

        // 2. State-specific message
        FlashMessage stateMessage = messageService.findByStateId(stateId);
        if (isValidMessage(stateMessage, currentDate)) {
            flashMessages.add(stateMessage.getMessage());
        }

        // Add all messages to the model
        if (!flashMessages.isEmpty()) {
            model.addAttribute("flashMessages", flashMessages);
        }

        StateRegistrationSystem igrMISDataEntry = igrMISDataEntryService.getStateRegistrationSystemByStateId(stateId);

        model.addAttribute("igrMISDataEntry", igrMISDataEntry);
        //List<DashBordDTO> stateDashboardDataList = dashBoardStateService.getStateDashBoardDataByStateIds();
      /*  model.addAttribute("stateDashboardDataList",stateDashboardDataList);*/
        return "pages/igr/igr_home";
    }



    @GetMapping("/getToken")
    @ResponseBody
    public String getToken(HttpServletRequest request) {

        token ="633eca23d39973d68da8af63962fba9ac2f9aa19920920e9977387d2851b3bdf";
        if (token != null) {
            return token; // Return the token if found
        } else {
            return "Token not found"; // Handle case when token is not found
        }
    }



   @GetMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
        }
        return "redirect:/loginPage?logout"; // Redirect to the login page with a logout parameter
    }

    @RequestMapping(value = "/daysSincePasswordChange", method = RequestMethod.GET)
    public String daysSincePasswordChange(Model model) {
           try {
            model.addAttribute("changepassword", new User());
            return "pages/userprofile/daysSincePasswordChange";
        } catch (Exception e) {
            model.addAttribute("errorMessage", "An error occurred while fetching the password change information.");
           return "redirect:/logout";
        }
    }

    @GetMapping("/ulb")
    public String loginULB(Model model, HttpServletRequest request) {

        return "pages/state/ulb_home";
    }

    @GetMapping("/ulb/naksha-home")
    public String nakshaHome(Model model,HttpSession session) {
        try {
            // Get logged-in user
            UserService userService = loogedInUserUtility.getLoggedinUser();

            CapacityBuilding existingData = buildingService.findByUlbMasterId(userService.getUserID());

            model.addAttribute("existingData", existingData);

            session.setAttribute("userId", userService.getUserID());

            return "pages/naksha/naksha_home";
        } catch (Exception e) {
             model.addAttribute("error", "Something went wrong while loading the Naksha home page.");
            return "error"; // Optional: Create a custom error page if needed
        }
    }


    @RequestMapping(value = "/dashboard-chart", method = RequestMethod.GET)
    public String dashboardChart(Model model) {
        List<State> stateList = stateService.findAllOrderByStateName();
        model.addAttribute("stateList", stateList);
           return "pages/reports/dashboardChart";
    }

    @GetMapping("/getStateComponentCharts")
    public ResponseEntity<Map<String, Object>> getStateComponentCharts(@RequestParam("stateId") String stateId) {
        boolean all = isAllStates(stateId);
        String stateName = all ? "All" : stateService.findActiveStateById(Long.valueOf(stateId))
                .map(State::getName)
                .orElse("");

        List<Map<String, Object>> components = new ArrayList<>();
        components.add(legacyRegisteredPoint(stateId, all));
        components.add(legacyRevenuePoint(stateId, all));
        components.add(sroModernizationPoint(stateId, all));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("stateId", stateId);
        body.put("stateName", stateName);
        body.put("components", components);
        return ResponseEntity.ok(body);
    }

    private Map<String, Object> legacyRegisteredPoint(String stateId, boolean all) {
        LegacyDigitizationReport report = null;
        try {
            List<LegacyDigitizationReport> rows = all
                    ? legacyDigitizationReportService.getGrandTotalFormatted()
                    : legacyDigitizationReportService.getByStateId(Integer.parseInt(stateId));
            if (rows != null && !rows.isEmpty()) {
                report = rows.get(0);
            }
        } catch (RuntimeException ignored) {
            report = null;
        }
        return componentPoint("Legacy Registered Documents Digitized (New)",
                report == null ? 0 : countOf(report.getLegacyTotalDigitisedPages()),
                report == null ? null : report.getLegacyTotalDigitisedPercent());
    }

    private Map<String, Object> legacyRevenuePoint(String stateId, boolean all) {
        LegacyRevenueReport report = null;
        try {
            List<LegacyRevenueReport> rows = all
                    ? legacyRevenueReportService.getGrandTotalFormatted()
                    : legacyRevenueReportService.getByStateId(Integer.parseInt(stateId));
            if (rows != null && !rows.isEmpty()) {
                report = rows.get(0);
            }
        } catch (RuntimeException ignored) {
            report = null;
        }
        return componentPoint("Legacy Revenue Record Digitized (New)",
                report == null ? 0 : countOf(report.getTotalDigitisedPages()),
                report == null ? null : report.getTotalDigitisedPercent());
    }

    private Map<String, Object> sroModernizationPoint(String stateId, boolean all) {
        SroModernizationReport report = null;
        try {
            List<SroModernizationReport> rows = all
                    ? sroModernizationReportService.getGrandTotalFormatted()
                    : sroModernizationReportService.getByStateId(Integer.parseInt(stateId));
            if (rows != null && !rows.isEmpty()) {
                report = rows.get(0);
            }
        } catch (RuntimeException ignored) {
            report = null;
        }
        return componentPoint("SROs Modernized on lines of Passport Seva Kendra (New)",
                report == null ? 0 : countOf(report.getSrosModernisedTotal()),
                report == null ? null : report.getSrosModernisedTotalPercent());
    }

    private static Map<String, Object> componentPoint(String name, int value, BigDecimal percentage) {
        Map<String, Object> point = new LinkedHashMap<>();
        point.put("name", name);
        point.put("value", value);
        point.put("percentage", percentage == null ? BigDecimal.ZERO : percentage);
        return point;
    }

    private static int countOf(Integer value) {
        return value == null ? 0 : value;
    }

    private static boolean isAllStates(String stateId) {
        return stateId == null || stateId.isBlank() || "all".equalsIgnoreCase(stateId) || "0".equals(stateId);
    }

    @GetMapping("/getStateData")
    public ResponseEntity<List<DashBordDTO>> getStateDataByStateId(
            @RequestParam("stateId") String stateId,
            HttpSession session,
            HttpServletRequest request) {

        if (isAllStates(stateId)) {
            DashBordDTO national = dashBoardService.getNationalDashBoardData();
            national.setName("All");
            if (national.getMrrCompletedOutOfTotalSanctionedPercent() == null
                    && national.getMrrCompletedOutOfTotalSanctionedPercentforDashboaerd() != null) {
                national.setMrrCompletedOutOfTotalSanctionedPercent(
                        BigDecimal.valueOf(national.getMrrCompletedOutOfTotalSanctionedPercentforDashboaerd()));
            }
            return ResponseEntity.ok(Collections.singletonList(national));
        }

        Long selectedStateId = Long.valueOf(stateId);

        // Fetch the state dashboard data from the session
        List<DashBordDTO> stateDashboardDataList =
                (List<DashBordDTO>) request.getSession().getAttribute("stateDashboardDataList");

        // If no data exists in session, fetch it from the service and sort by name
        if (stateDashboardDataList == null) {
            stateDashboardDataList = dashBoardStateService.getStateDashBoardDataByStateIds();

            // Optionally, save the data back into the session for future requests
            request.getSession().setAttribute("stateDashboardDataList", stateDashboardDataList);
        }

        // Filter the list based on the provided stateId
        List<DashBordDTO> filteredList = stateDashboardDataList.stream()
                .filter(dto -> Objects.equals(dto.getStateId(), selectedStateId.intValue())) // Null-safe comparison
                .collect(Collectors.toList());

        // Return the filtered data wrapped in ResponseEntity
        return ResponseEntity.ok(filteredList);
    }

    @RequestMapping(value = "/naksha-dashboard", method = RequestMethod.GET)
    public String nakshaDashboard(Model model) {
        nakshaMISDataService.loadMisVendorData();
        ulbMasterService.loadVendorData();
        buildingService.capacityBuildingData();
        groundTruthingDetailService.loadGroundTruthingDetailData();
        int total = nakshaMISDataService.getTotalRoversFromExistingStates();
        model.addAttribute("totalStatesWithExistingRovers", total);
        List<String> stateNamesList = nakshaMISDataService.getDistinctStateNames();
        model.addAttribute("stateNamesList", stateNamesList);
        return "pages/naksha/nakshaDashboard";

    }
    public static String formatToKOrM(long value) {

        if (value >= 1_000_000) {
            return String.format("%.1fM", value / 1_000_000.0)
                    .replace(".0M", "M");
        }

        if (value >= 1_000) {
            return String.format("%.0fK", value / 1_000.0);
        }

        return String.valueOf(value);
    }


    // ✅ Helper method to check date validity






}

