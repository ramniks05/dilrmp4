package in.gov.dilrmp.services.physicalProgressServices;

import in.gov.dilrmp.Scheduler.models.DistrictMapDigitizationReportBackup;
import in.gov.dilrmp.Scheduler.models.DistrictMrrViewReportBackup;
import in.gov.dilrmp.Scheduler.models.DistrictRcmsReportBackup;
import in.gov.dilrmp.Scheduler.models.DistrictSurveyResurveyViewReportBackup;
import in.gov.dilrmp.Scheduler.models.clr.DistrictClrReportViewBackup;
import in.gov.dilrmp.Scheduler.models.linkedaadhaar.DistrictLinkedAadhaarViewReportBackup;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.reportDTO.MapDigitizationReport.DistrictMapDigitizationReport;
import in.gov.dilrmp.models.reportDTO.MapDigitizationReport.MapDigitizationReport;
import in.gov.dilrmp.models.reportDTO.clr.DistrictClrReportView;
import in.gov.dilrmp.models.reportDTO.clr.StateClrReportView;
import in.gov.dilrmp.models.reportDTO.legacy.DistrictLegacyDigitizationReport;
import in.gov.dilrmp.models.reportDTO.legacy.LegacyDigitizationReport;
import in.gov.dilrmp.models.reportDTO.legacyRevenue.DistrictLegacyRevenueReport;
import in.gov.dilrmp.models.reportDTO.legacyRevenue.LegacyRevenueReport;
import in.gov.dilrmp.models.reportDTO.linkedaadhaar.DistrictLinkedAadhaarViewReport;
import in.gov.dilrmp.models.reportDTO.linkedaadhaar.LinkedAadharViewReport;
import in.gov.dilrmp.models.reportDTO.mrr.DistrictMrrViewReport;
import in.gov.dilrmp.models.reportDTO.mrr.MrrViewReport;
import in.gov.dilrmp.models.reportDTO.rcms.DistrictRcmsReportDTO;
import in.gov.dilrmp.models.reportDTO.rcms.RcmsReportDTO;
import in.gov.dilrmp.models.reportDTO.sroModernization.DistrictSroModernizationReport;
import in.gov.dilrmp.models.reportDTO.sroModernization.SroModernizationReport;
import in.gov.dilrmp.models.reportDTO.surveyresurvey.DistrictSurveyResurveyViewReport;
import in.gov.dilrmp.models.reportDTO.surveyresurvey.SurveyResurveyViewReport;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import in.gov.dilrmp.services.physicalProgressServices.StateReportsAsOnDateService.Component;
import in.gov.dilrmp.utils.AadhaarReportV5Enricher;
import in.gov.dilrmp.utils.ClrReportV5Enricher;
import in.gov.dilrmp.utils.LegacyDigitizationReportBuilder;
import in.gov.dilrmp.utils.LegacyRevenueReportBuilder;
import in.gov.dilrmp.utils.MapDigitizationReportV5Enricher;
import in.gov.dilrmp.utils.SroModernizationReportBuilder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * District-wise physical progress reports of one State as on a past date.
 * District rows come from the nightly district report view backups (latest snapshot on or before the date);
 * fields that are not in those backups (v5 fields, legacy and SRO modernization figures) come from the
 * district data-entry history as on the date. The State total row is the State row of the State-level
 * as-on-date report. For today or later the live district reports are returned.
 */
@Service
public class DistrictReportsAsOnDateService {

    public static class DistrictSnapshot {
        private final List<?> districtList;
        private final List<?> stateTotal;
        private final String stateName;
        private final LocalDate snapshotDate;
        private final boolean live;

        DistrictSnapshot(List<?> districtList, List<?> stateTotal, String stateName, LocalDate snapshotDate, boolean live) {
            this.districtList = districtList;
            this.stateTotal = stateTotal;
            this.stateName = stateName;
            this.snapshotDate = snapshotDate;
            this.live = live;
        }

        public List<?> getDistrictList() { return districtList; }
        public List<?> getStateTotal() { return stateTotal; }
        public String getStateName() { return stateName; }
        /** Date of the district snapshot used; null when nothing was saved on or before the requested date. */
        public LocalDate getSnapshotDate() { return snapshotDate; }
        public boolean isLive() { return live; }
    }

    /** SRO (registration) is reported by the IGR per State only. */
    public static boolean supportsDistricts(Component component) {
        return component != Component.SRO;
    }

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    StateReportsAsOnDateService stateReportsAsOnDateService;
    @Autowired
    StateRepositry stateRepositry;

    @Autowired
    DistrictCLRService districtCLRService;
    @Autowired
    DistrictAadharSService districtAadharSService;
    @Autowired
    DistrictMAPService districtMAPService;
    @Autowired
    DistrictMRRService districtMRRService;
    @Autowired
    DistrictSurveyService districtSurveyService;
    @Autowired
    DistrictRCMSService districtRCMSService;
    @Autowired
    LegacyDigitizationReportService legacyDigitizationReportService;
    @Autowired
    SroModernizationReportService sroModernizationReportService;
    @Autowired
    LegacyRevenueReportService legacyRevenueReportService;

    @Autowired
    ClrReportV5Enricher clrReportV5Enricher;
    @Autowired
    AadhaarReportV5Enricher aadhaarReportV5Enricher;
    @Autowired
    MapDigitizationReportV5Enricher mapDigitizationReportV5Enricher;
    @Autowired
    LegacyDigitizationReportBuilder legacyDigitizationReportBuilder;
    @Autowired
    SroModernizationReportBuilder sroModernizationReportBuilder;
    @Autowired
    LegacyRevenueReportBuilder legacyRevenueReportBuilder;

    public DistrictSnapshot getReportAsOn(Component component, Long stateId, LocalDate asOnDate) {
        if (!supportsDistricts(component)) {
            throw new IllegalArgumentException(component + " has no district-wise report");
        }
        String stateName = stateRepositry.findById(stateId).map(State::getName).orElse("");
        if (!asOnDate.isBefore(LocalDate.now())) {
            return live(component, stateId, stateName);
        }
        switch (component) {
            case CLR: return clr(stateId, stateName, asOnDate);
            case AADHAAR: return aadhaar(stateId, stateName, asOnDate);
            case MAP: return map(stateId, stateName, asOnDate);
            case MRR: return mrr(stateId, stateName, asOnDate);
            case SURVEY: return survey(stateId, stateName, asOnDate);
            case RCMS: return rcms(stateId, stateName, asOnDate);
            case LEGACY: return legacy(stateId, stateName, asOnDate);
            case SRO_MODERNIZATION: return sroModernization(stateId, stateName, asOnDate);
            case LEGACY_REVENUE: return legacyRevenue(stateId, stateName, asOnDate);
            default: throw new IllegalArgumentException("Unknown component " + component);
        }
    }

    private DistrictSnapshot live(Component component, Long stateId, String stateName) {
        List<?> districts;
        List<?> total;
        switch (component) {
            case CLR:
                districts = districtCLRService.getDistrictReportsByStateId(stateId);
                total = districtCLRService.getClrListByStateId(stateId);
                break;
            case AADHAAR:
                districts = districtAadharSService.getDistrictListByStateId(stateId);
                total = districtAadharSService.getStateListByStateList(stateId);
                break;
            case MAP:
                districts = districtMAPService.getDistrictMAPModelsByStateId(stateId);
                total = districtMAPService.getStateListByStateLgdCode(stateId);
                break;
            case MRR:
                districts = districtMRRService.getDistrictReportsByStateId(stateId);
                total = districtMRRService.getMrrListByStateId(stateId);
                break;
            case SURVEY:
                districts = districtSurveyService.getDistrictListByStateId(stateId);
                total = districtSurveyService.getStateListByStateId(stateId);
                break;
            case RCMS:
                districts = districtRCMSService.getDistrictListByStateId(stateId);
                total = districtRCMSService.getStateListByStateId(stateId);
                break;
            case LEGACY:
                districts = legacyDigitizationReportService.getDistrictListByStateId(stateId);
                total = legacyDigitizationReportService.getStateListForDistrictPage(stateId);
                break;
            case SRO_MODERNIZATION:
                districts = sroModernizationReportService.getDistrictListByStateId(stateId);
                total = sroModernizationReportService.getStateTotalsForDistrictPage(stateId);
                break;
            case LEGACY_REVENUE:
                districts = legacyRevenueReportService.getDistrictListByStateId(stateId);
                total = legacyRevenueReportService.getStateListForDistrictPage(stateId);
                break;
            default:
                throw new IllegalArgumentException("Unknown component " + component);
        }
        return new DistrictSnapshot(districts, total, stateName, LocalDate.now(), true);
    }

    private DistrictSnapshot clr(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_clr_report_view_backup", asOnDate);
        List<DistrictClrReportView> districts = copyRows(
                backupRows(DistrictClrReportViewBackup.class, "district_clr_report_view_backup", snapshotDate, stateId),
                DistrictClrReportView::new, (b, r) -> { }, DistrictClrReportView::getDistrictName);
        List<StateClrReportView> total = stateTotal(Component.CLR, asOnDate, stateId, StateClrReportView::getStateId);
        if (!total.isEmpty()) {
            StateClrReportView state = total.get(0);
            for (DistrictClrReportView d : districts) {
                d.setRorAvailableOnline(state.getRorAvailableOnline());
                d.setDigitallySignedRorAvailable(state.getDigitallySignedRorAvailable());
                d.setDigitallySignedRorLegallyValid(state.getDigitallySignedRorLegallyValid());
                d.setOnlineMutationFacility(state.getOnlineMutationFacility());
                d.setAutoTriggerMutation(state.getAutoTriggerMutation());
                d.setLandRecordsOnlineFromRegistrationSystem(state.getLandRecordsOnlineFromRegistrationSystem());
                d.setRevenueCourtProceedingsPaperless(state.getRevenueCourtProceedingsPaperless());
                d.setCaseFilingRedFlaggedInLandRecordsFromCivilCourts(state.getCaseFilingRedFlaggedInLandRecordsFromCivilCourts());
            }
        }
        Map<Long, int[]> entries = entryValuesAsOn(asOnDate, stateId, new String[][]{
                {"ror_with_cadastral_map", "ror_with_cadastral_map"}});
        clrReportV5Enricher.enrichDistrictReports(districts, stateId, column(entries, 0));
        total.forEach(t -> clrReportV5Enricher.applyRorWithCadastralMap(t, sum(entries, 0)));
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot aadhaar(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_linked_aadhaar_view_report_backup", asOnDate);
        List<DistrictLinkedAadhaarViewReport> districts = copyRows(
                backupRows(DistrictLinkedAadhaarViewReportBackup.class, "district_linked_aadhaar_view_report_backup", snapshotDate, stateId),
                DistrictLinkedAadhaarViewReport::new, (b, r) -> {
                    DistrictLinkedAadhaarViewReportBackup backup = (DistrictLinkedAadhaarViewReportBackup) b;
                    r.setVillagesWith100PercentRorLinkedAadhaar(toInteger(backup.getVillagesWith100PercentRorLinkedAadhaar()));
                    r.setRorLinkedWithAadhaar(toInteger(backup.getRorLinkedWithAadhaar()));
                    r.setRorLinkedWithMobileNumber(toInteger(backup.getRorLinkedWithMobileNumber()));
                }, DistrictLinkedAadhaarViewReport::getDistrictName);
        List<LinkedAadharViewReport> total = stateTotal(Component.AADHAAR, asOnDate, stateId, LinkedAadharViewReport::getStateId);
        Map<Long, int[]> entries = entryValuesAsOn(asOnDate, stateId, new String[][]{
                {"ror_linked_with_address", "ror_linked_with_address"},
                {"total_land_owners", "total_land_owners"},
                {"land_owners_aadhar", "land_owners_aadhar"},
                {"land_owners_linked_with_mobile", "land_owners_linked_with_mobile"},
                {"land_owners_linked_with_address", "land_owners_linked_with_address"}});
        Map<Long, int[]> land = new HashMap<>();
        entries.forEach((id, v) -> land.put(id, new int[]{v[1], v[2], v[3], v[4]}));
        aadhaarReportV5Enricher.enrichDistrictReports(districts, column(entries, 0), land);
        int[] landTotal = {sum(entries, 1), sum(entries, 2), sum(entries, 3), sum(entries, 4)};
        total.forEach(t -> aadhaarReportV5Enricher.applyStateTotals(t, sum(entries, 0), landTotal));
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot map(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_map_digitization_report_backup", asOnDate);
        List<DistrictMapDigitizationReport> districts = copyRows(
                backupRows(DistrictMapDigitizationReportBackup.class, "district_map_digitization_report_backup", snapshotDate, stateId),
                DistrictMapDigitizationReport::new, (b, r) -> {
                    Integer districtId = ((DistrictMapDigitizationReportBackup) b).getDistrictId();
                    r.setDistrictId(districtId == null ? null : districtId.longValue());
                }, DistrictMapDigitizationReport::getDistrictName);
        Integer stateLgd = stateRepositry.findById(stateId).map(State::getLgdCode).orElse(null);
        List<MapDigitizationReport> total = stateTotal(Component.MAP, asOnDate, stateLgd == null ? stateId : stateLgd.longValue(),
                r -> r.getLgdCode() == null ? null : r.getLgdCode().longValue());
        Map<Long, int[]> entries = entryValuesAsOn(asOnDate, stateId, new String[][]{
                {"total_damaged_missing_maps", "total_damaged_missing_maps"}});
        mapDigitizationReportV5Enricher.enrichDistrictReports(districts, column(entries, 0));
        total.forEach(t -> mapDigitizationReportV5Enricher.applyDamagedMissingMaps(t, sum(entries, 0)));
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot mrr(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_mrr_view_report_backup", asOnDate);
        List<DistrictMrrViewReport> districts = mrrDistricts(stateId, snapshotDate);
        List<MrrViewReport> total = stateTotal(Component.MRR, asOnDate, stateId, MrrViewReport::getStateId);
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot survey(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_survey_resurvey_view_report_backup", asOnDate);
        List<DistrictSurveyResurveyViewReport> districts = copyRows(
                backupRows(DistrictSurveyResurveyViewReportBackup.class, "district_survey_resurvey_view_report_backup", snapshotDate, stateId),
                DistrictSurveyResurveyViewReport::new, (b, r) -> { }, DistrictSurveyResurveyViewReport::getDistrictName);
        List<SurveyResurveyViewReport> total = stateTotal(Component.SURVEY, asOnDate, stateId, SurveyResurveyViewReport::getStateId);
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot rcms(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_rcms_report_backup", asOnDate);
        List<DistrictRcmsReportDTO> districts = copyRows(
                backupRows(DistrictRcmsReportBackup.class, "district_rcms_report_backup", snapshotDate, stateId),
                DistrictRcmsReportDTO::new, (b, r) -> {
                    Integer tehsils = ((DistrictRcmsReportBackup) b).getTotalTehsils();
                    r.setTotalTehsils(tehsils == null ? null : tehsils.longValue());
                }, DistrictRcmsReportDTO::getDistrictName);
        List<RcmsReportDTO> total = stateTotal(Component.RCMS, asOnDate, stateId, RcmsReportDTO::getStateId);
        if (!total.isEmpty()) {
            RcmsReportDTO state = total.get(0);
            for (DistrictRcmsReportDTO d : districts) {
                d.setERcmsAvailable(state.getERcmsAvailable());
                d.setAffidavitFilingOnline(state.getAffidavitFilingOnline());
                d.setCauseListGenerationOnline(state.getCauseListGenerationOnline());
                d.setNoticeToDefendantsOnline(state.getNoticeToDefendantsOnline());
                d.setCounterAffidavitFilingOnline(state.getCounterAffidavitFilingOnline());
                d.setProceedingsTypingDirectlyOnline(state.getProceedingsTypingDirectlyOnline());
                d.setUploadingRevenueCourtOrdersOnline(state.getUploadingRevenueCourtOrdersOnline());
                d.setLandRecordsOnlineFromRevenueCourtSystem(state.getLandRecordsOnlineFromRevenueCourtSystem());
                d.setRevenueCourtProceedingsPaperless(state.getRevenueCourtProceedingsPaperless());
                d.setLandRecordsOnlineForCivilCourts(state.getLandRecordsOnlineForCivilCourts());
                d.setCaseFilingRedFlaggedInLandRecordsFromCivilCourts(state.getCaseFilingRedFlaggedInLandRecordsFromCivilCourts());
                d.setCaseFilingRedFlaggedInLandRecords(state.getCaseFilingRedFlaggedInLandRecords());
            }
        }
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot legacy(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_mrr_view_report_backup", asOnDate);
        List<DistrictLegacyDigitizationReport> districts = mrrDistricts(stateId, snapshotDate).stream()
                .map(legacyDigitizationReportBuilder::fromMrrDistrict).collect(Collectors.toList());
        legacyDigitizationReportBuilder.enrichDistrictReports(districts, stateId, entryRows(asOnDate, stateId, new String[][]{
                {"legacy_total_pages", "legacy_total_pages"},
                {"legacy_digitised_state_funds_pages", "legacy_digitised_state_funds_pages"},
                {"legacy_dilrmp_sanctioned_pages", "legacy_dilrmp_sanctioned_pages"},
                {"legacy_digitised_dilrmp_funds_pages", "legacy_digitised_dilrmp_funds_pages"},
                {"legacy_total_digitised_pages", "legacy_total_digitised_pages"},
                {"legacy_digitised_upto_year", "legacy_digitised_upto_year"}}));
        List<LegacyDigitizationReport> total = stateTotal(Component.LEGACY, asOnDate, stateId, LegacyDigitizationReport::getStateId);
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot sroModernization(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_mrr_view_report_backup", asOnDate);
        List<DistrictSroModernizationReport> districts = mrrDistricts(stateId, snapshotDate).stream()
                .map(sroModernizationReportBuilder::fromMrrDistrict).collect(Collectors.toList());
        sroModernizationReportBuilder.enrichDistrictReports(districts, stateId, entryRows(asOnDate, stateId, new String[][]{
                {"total_sro", "totalsro"},
                {"sro_computerized", "sro_computerized"},
                {"sros_modernised_state_funds", "sros_modernised_state_funds"},
                {"sros_modernised_dilrmp_funds", "sros_modernised_dilrmp_funds"}}));
        List<SroModernizationReport> total = stateTotal(Component.SRO_MODERNIZATION, asOnDate, stateId, SroModernizationReport::getStateId);
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private DistrictSnapshot legacyRevenue(Long stateId, String stateName, LocalDate asOnDate) {
        LocalDate snapshotDate = latestBackupDate("district_mrr_view_report_backup", asOnDate);
        List<DistrictLegacyRevenueReport> districts = mrrDistricts(stateId, snapshotDate).stream()
                .map(legacyRevenueReportBuilder::fromMrrDistrict).collect(Collectors.toList());
        legacyRevenueReportBuilder.enrichDistrictReports(districts, stateId, entryRows(asOnDate, stateId, new String[][]{
                {"revenue_legacy_total_pages", "revenue_legacy_total_pages"},
                {"revenue_legacy_digitised_state_funds_pages", "revenue_legacy_digitised_state_funds_pages"},
                {"0", "0"},
                {"revenue_legacy_digitised_dilrmp_funds_pages", "revenue_legacy_digitised_dilrmp_funds_pages"},
                {"revenue_legacy_digitised_upto_year", "revenue_legacy_digitised_upto_year"}}));
        List<LegacyRevenueReport> total = stateTotal(Component.LEGACY_REVENUE, asOnDate, stateId, LegacyRevenueReport::getStateId);
        return snapshot(districts, total, stateName, snapshotDate);
    }

    private List<DistrictMrrViewReport> mrrDistricts(Long stateId, LocalDate snapshotDate) {
        return copyRows(
                backupRows(DistrictMrrViewReportBackup.class, "district_mrr_view_report_backup", snapshotDate, stateId),
                DistrictMrrViewReport::new, (b, r) -> {
                    DistrictMrrViewReportBackup backup = (DistrictMrrViewReportBackup) b;
                    r.setMrrSanctioned(toInteger(backup.getMrrSanctioned()));
                    r.setMrrCompleted(toInteger(backup.getMrrCompleted()));
                }, DistrictMrrViewReport::getDistrictName);
    }

    private static DistrictSnapshot snapshot(List<?> districts, List<?> total, String stateName, LocalDate snapshotDate) {
        if (snapshotDate == null) {
            return new DistrictSnapshot(Collections.emptyList(), Collections.emptyList(), stateName, null, false);
        }
        return new DistrictSnapshot(districts, total, stateName, snapshotDate, false);
    }

    @SuppressWarnings("unchecked")
    private <S> List<S> stateTotal(Component component, LocalDate asOnDate, Long stateKey, Function<S, Long> keyOf) {
        List<S> states = (List<S>) stateReportsAsOnDateService.getReportAsOn(component, asOnDate).getStateList();
        List<S> out = new ArrayList<>();
        for (S s : states) {
            if (stateKey != null && stateKey.equals(keyOf.apply(s))) {
                out.add(s);
            }
        }
        return out;
    }

    private LocalDate latestBackupDate(String table, LocalDate asOnDate) {
        Object value = entityManager.createNativeQuery(
                        "SELECT MAX(backup_date) FROM " + table + " WHERE backup_date <= :asOnDate")
                .setParameter("asOnDate", asOnDate)
                .getSingleResult();
        if (value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate();
        }
        return value instanceof LocalDate ? (LocalDate) value : null;
    }

    /** One row per district (the last saved if the backup ran twice that day). */
    @SuppressWarnings("unchecked")
    private <B> List<B> backupRows(Class<B> entity, String table, LocalDate snapshotDate, Long stateId) {
        if (snapshotDate == null) {
            return Collections.emptyList();
        }
        return entityManager.createNativeQuery(
                        "SELECT DISTINCT ON (district_id) * FROM " + table
                                + " WHERE backup_date = :backupDate AND state_id = :stateId"
                                + " ORDER BY district_id, id DESC", entity)
                .setParameter("backupDate", snapshotDate)
                .setParameter("stateId", stateId)
                .getResultList();
    }

    private static <B, V> List<V> copyRows(List<B> backups, Supplier<V> factory,
                                           java.util.function.BiConsumer<Object, V> fix,
                                           Function<V, String> nameOf) {
        List<V> rows = new ArrayList<>();
        for (B backup : backups) {
            V row = factory.get();
            BeanUtils.copyProperties(backup, row);
            fix.accept(backup, row);
            rows.add(row);
        }
        rows.sort(Comparator.comparing(nameOf, Comparator.nullsLast(String::compareToIgnoreCase)));
        return rows;
    }

    /**
     * District data-entry values of one State as on a date: the latest backup row on or before the date,
     * else the current entry when it was last updated on or before the date.
     * Each column is {live table expression, backup table expression}; both are fixed SQL, never user input.
     */
    @SuppressWarnings("unchecked")
    private Map<Long, int[]> entryValuesAsOn(LocalDate asOnDate, Long stateId, String[][] columns) {
        StringBuilder live = new StringBuilder();
        StringBuilder backup = new StringBuilder();
        for (String[] c : columns) {
            live.append(", CAST(COALESCE(").append(c[0]).append(", 0) AS bigint)");
            backup.append(", CAST(COALESCE(").append(c[1]).append(", 0) AS bigint)");
        }
        String sql = "WITH hist AS (SELECT DISTINCT ON (district_id) district_id" + backup
                + " FROM districtmisdata_entry_backup WHERE backup_date <= :asOnDate AND state_id = :stateId"
                + " ORDER BY district_id, backup_date DESC, id DESC) "
                + "SELECT * FROM hist UNION ALL "
                + "SELECT district_id" + live + " FROM district_mis_data_entry"
                + " WHERE state_id = :stateId AND CAST(last_update_on_date AS date) <= :asOnDate"
                + " AND district_id NOT IN (SELECT district_id FROM hist)";
        List<Object[]> rows = entityManager.createNativeQuery(sql)
                .setParameter("asOnDate", asOnDate)
                .setParameter("stateId", stateId)
                .getResultList();
        Map<Long, int[]> values = new HashMap<>();
        for (Object[] row : rows) {
            int[] v = new int[columns.length];
            for (int i = 0; i < v.length; i++) {
                v[i] = row[i + 1] == null ? 0 : ((Number) row[i + 1]).intValue();
            }
            values.put(((Number) row[0]).longValue(), v);
        }
        return values;
    }

    /** Same values shaped like the live per-district queries: [districtId, col1, col2, ...]. */
    private List<Object[]> entryRows(LocalDate asOnDate, Long stateId, String[][] columns) {
        List<Object[]> rows = new ArrayList<>();
        entryValuesAsOn(asOnDate, stateId, columns).forEach((id, v) -> {
            Object[] row = new Object[v.length + 1];
            row[0] = id;
            for (int i = 0; i < v.length; i++) {
                row[i + 1] = v[i];
            }
            rows.add(row);
        });
        return rows;
    }

    private static Map<Long, Integer> column(Map<Long, int[]> values, int index) {
        Map<Long, Integer> out = new HashMap<>();
        values.forEach((id, v) -> out.put(id, v[index]));
        return out;
    }

    private static int sum(Map<Long, int[]> values, int index) {
        int total = 0;
        for (int[] v : values.values()) {
            total += v[index];
        }
        return total;
    }

    private static Integer toInteger(Long value) {
        return value == null ? null : value.intValue();
    }
}
