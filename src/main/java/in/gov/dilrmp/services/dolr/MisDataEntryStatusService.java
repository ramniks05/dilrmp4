package in.gov.dilrmp.services.dolr;

import in.gov.dilrmp.Scheduler.models.DistrictMISDataEntryBackup;
import in.gov.dilrmp.Scheduler.models.StateMISDataEntryBackup;
import in.gov.dilrmp.Scheduler.models.StateRegistrationSystemBackup;
import in.gov.dilrmp.Scheduler.repositories.DistrictMISDataEntryBackupRepository;
import in.gov.dilrmp.Scheduler.repositories.StateMISDataEntryBackupRepository;
import in.gov.dilrmp.Scheduler.repositories.StateRegistrationSystemBackupRepository;
import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISDataEntry;
import in.gov.dilrmp.models.dataEntryModel.StateMISDataEntry;
import in.gov.dilrmp.models.dataEntryModel.StateRegistrationSystem;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.DistrictMISDataEntryRepository;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.IgrMISDataEntryRepository;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.StateMISDataEntryRepository;
import in.gov.dilrmp.services.administrativeBoundry.DistrictService;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only current / previous / last-changed view of the existing State MIS
 * and IGR MIS rows. Nightly backups are full snapshots, so a field's last
 * updated date is the snapshot date on which that field's value actually changed.
 */
@Service
public class MisDataEntryStatusService {

    private static final String BLANK = "-";
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @Autowired
    private StateService stateService;
    @Autowired
    private DistrictService districtService;
    @Autowired
    private StateMISDataEntryRepository stateMisRepository;
    @Autowired
    private StateMISDataEntryBackupRepository stateMisBackupRepository;
    @Autowired
    private IgrMISDataEntryRepository igrRepository;
    @Autowired
    private DistrictMISDataEntryRepository districtMisRepository;
    @Autowired
    private DistrictMISDataEntryBackupRepository districtMisBackupRepository;
    @Autowired
    private StateRegistrationSystemBackupRepository igrBackupRepository;

    @Transactional(readOnly = true)
    public List<State> states() {
        List<State> states = stateService.findAllOrderByStateName();
        List<State> usable = new ArrayList<State>();
        for (State state : states) {
            if (state.getId() != null && state.getId().longValue() == 999L) {
                continue;
            }
            if (state.getLgdCode() != null && state.getLgdCode().intValue() == 999) {
                continue;
            }
            usable.add(state);
        }
        return usable;
    }

    @Transactional(readOnly = true)
    public Report stateReport(Long stateId) {
        State state = findState(stateId);
        if (state == null) {
            return Report.empty();
        }
        StateMISDataEntry current = stateMisRepository.findByState_Id(state.getId());
        List<StateMISDataEntryBackup> backups =
                stateMisBackupRepository.findByState_IdOrderByBackupDateAscIdAsc(state.getId());
        List<Snap> timeline = new ArrayList<Snap>();
        for (StateMISDataEntryBackup backup : backups) {
            timeline.add(new Snap(backup.getBackupDate(), readState(backup)));
        }
        if (current != null) {
            String[] now = readState(current);
            if (timeline.isEmpty() || !Arrays.equals(now, timeline.get(timeline.size() - 1).values)) {
                LocalDate changedOn = current.getUpdateOnDate() != null
                        ? current.getUpdateOnDate() : current.getCreatedOnDate();
                timeline.add(new Snap(changedOn, now));
            }
        }
        return new Report(state.getName(), !timeline.isEmpty(), compare(STATE_QUESTIONS, timeline));
    }

    @Transactional(readOnly = true)
    public Report igrReport(Long stateId) {
        State state = findState(stateId);
        if (state == null) {
            return Report.empty();
        }
        StateRegistrationSystem current = igrRepository.findByState_Id(state.getId());
        List<StateRegistrationSystemBackup> backups =
                igrBackupRepository.findByState_IdOrderByBackupDateAscIdAsc(state.getId());
        List<Snap> timeline = new ArrayList<Snap>();
        for (StateRegistrationSystemBackup backup : backups) {
            timeline.add(new Snap(backup.getBackupDate(), readIgr(backup)));
        }
        if (current != null) {
            String[] now = readIgr(current);
            if (timeline.isEmpty() || !Arrays.equals(now, timeline.get(timeline.size() - 1).values)) {
                LocalDate changedOn = current.getUpdateOnDate() != null
                        ? current.getUpdateOnDate() : current.getCreatedOnDate();
                timeline.add(new Snap(changedOn, now));
            }
        }
        return new Report(state.getName(), !timeline.isEmpty(), compare(IGR_QUESTIONS, timeline));
    }

    @Transactional(readOnly = true)
    public List<District> districts(Long stateId) {
        if (findState(stateId) == null) {
            return new ArrayList<District>();
        }
        List<District> districts = districtService.findAllDistrictByStateID(stateId);
        if (districts == null) {
            return new ArrayList<District>();
        }
        List<District> copy = new ArrayList<District>(districts);
        copy.sort(Comparator.comparing(District::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return copy;
    }

    @Transactional(readOnly = true)
    public Report districtReport(Long stateId, Long districtId) {
        State state = findState(stateId);
        if (state == null) {
            return Report.empty();
        }
        District district = findDistrict(state.getId(), districtId);
        if (district == null) {
            return new Report(state.getName(), "", false, new ArrayList<Row>(), new ArrayList<Component>());
        }
        DistrictMISDataEntry current = districtMisRepository.findByDistrictId(district.getId());
        List<DistrictMISDataEntryBackup> backups =
                districtMisBackupRepository.findByDistrict_IdOrderByBackupDateAscIdAsc(district.getId());
        List<Snap> timeline = new ArrayList<Snap>();
        for (DistrictMISDataEntryBackup backup : backups) {
            timeline.add(new Snap(backup.getBackupDate(), readDistrict(backup)));
        }
        if (current != null) {
            String[] now = readDistrict(current);
            if (timeline.isEmpty() || !Arrays.equals(now, timeline.get(timeline.size() - 1).values)) {
                timeline.add(new Snap(toDate(current.getUpdateOnDate(), current.getCreatedOnDate()), now));
            }
        }
        if (timeline.isEmpty()) {
            return new Report(state.getName(), district.getName(), false, new ArrayList<Row>(), new ArrayList<Component>());
        }
        List<Row> rows = compare(DISTRICT_QUESTIONS, timeline);
        return new Report(state.getName(), district.getName(), true, rows, districtComponents(rows));
    }

    private District findDistrict(Long stateId, Long districtId) {
        if (districtId == null) {
            return null;
        }
        for (District district : districts(stateId)) {
            if (district.getId().equals(districtId)) {
                return district;
            }
        }
        return null;
    }

    private static LocalDate toDate(LocalDateTime updated, LocalDateTime created) {
        if (updated != null) {
            return updated.toLocalDate();
        }
        return created == null ? null : created.toLocalDate();
    }

    private List<Component> districtComponents(List<Row> rows) {
        List<Component> components = new ArrayList<Component>();
        for (int tab = 0; tab < DISTRICT_TAB_NAMES.length; tab++) {
            components.add(new Component(
                    DISTRICT_TAB_IDS[tab],
                    DISTRICT_TAB_NAMES[tab],
                    new ArrayList<Row>(rows.subList(DISTRICT_TAB_FROM[tab], DISTRICT_TAB_TO[tab]))));
        }
        return components;
    }

    @Transactional(readOnly = true)
    public List<DecreaseState> statesWithDecrease() {
        return new ArrayList<DecreaseState>(collectDecreases().values());
    }

    /**
     * Decreases whose last-updated date falls in the range. One date is that day.
     * The two dates are inclusive. A later "from" and earlier "to" are swapped.
     */
    @Transactional(readOnly = true)
    public List<DecreaseState> statesWithDecreaseBetween(LocalDate from, LocalDate to) {
        LocalDate start = from;
        LocalDate end = to;
        if (start == null && end == null) {
            return new ArrayList<DecreaseState>();
        }
        if (start == null) {
            start = end;
        }
        if (end == null) {
            end = start;
        }
        if (start.isAfter(end)) {
            LocalDate swap = start;
            start = end;
            end = swap;
        }
        List<DecreaseState> matched = new ArrayList<DecreaseState>();
        for (DecreaseState state : statesWithDecrease()) {
            DecreaseState copy = filterState(state, start, end);
            if (copy.getQuestionCount() > 0) {
                matched.add(copy);
            }
        }
        return matched;
    }

    public DecreaseState filterByDate(DecreaseState state, LocalDate from, LocalDate to) {
        if (state == null || (from == null && to == null)) {
            return state;
        }
        LocalDate start = from == null ? to : from;
        LocalDate end = to == null ? start : to;
        if (start.isAfter(end)) {
            LocalDate swap = start;
            start = end;
            end = swap;
        }
        return filterState(state, start, end);
    }

    private DecreaseState filterState(DecreaseState state, LocalDate start, LocalDate end) {
        DecreaseState copy = new DecreaseState(state.getStateId(), state.getStateName());
        for (DecreaseRow row : state.getStateRows()) {
            if (updatedInRange(row.getLastUpdated(), start, end)) {
                copy.stateRows.add(row);
            }
        }
        for (DecreaseRow row : state.getIgrRows()) {
            if (updatedInRange(row.getLastUpdated(), start, end)) {
                copy.igrRows.add(row);
            }
        }
        for (DecreaseDistrict district : state.getDistricts()) {
            for (DecreaseRow row : district.getRows()) {
                if (updatedInRange(row.getLastUpdated(), start, end)) {
                    copy.district(district.getDistrictId(), district.getDistrictName()).rows.add(row);
                }
            }
        }
        return copy;
    }

    private static boolean updatedInRange(String lastUpdated, LocalDate from, LocalDate to) {
        if (lastUpdated == null || lastUpdated.trim().isEmpty() || BLANK.equals(lastUpdated.trim())) {
            return false;
        }
        try {
            LocalDate date = LocalDate.parse(lastUpdated.trim(), DISPLAY);
            return !date.isBefore(from) && !date.isAfter(to);
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    /**
     * Six queries: current row and nightly backup history for State MIS, IGR MIS,
     * and District MIS. A decrease is a numeric answer whose current value is lower
     * than the value before the last change.
     */
    private Map<Long, DecreaseState> collectDecreases() {
        Map<Long, DecreaseState> buckets = new HashMap<Long, DecreaseState>();
        scanStateMis(buckets);
        scanIgrMis(buckets);
        scanDistrictMis(buckets);
        List<DecreaseState> ordered = new ArrayList<DecreaseState>(buckets.values());
        ordered.sort(Comparator.comparing(DecreaseState::getStateName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        Map<Long, DecreaseState> result = new LinkedHashMap<Long, DecreaseState>();
        for (DecreaseState state : ordered) {
            state.districts.sort(Comparator.comparing(DecreaseDistrict::getDistrictName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
            if (state.getQuestionCount() > 0) {
                result.put(state.stateId, state);
            }
        }
        return result;
    }

    private void scanStateMis(Map<Long, DecreaseState> buckets) {
        Map<Long, List<StateMISDataEntryBackup>> history = new HashMap<Long, List<StateMISDataEntryBackup>>();
        for (StateMISDataEntryBackup backup : stateMisBackupRepository.findAllWithStateOrderByBackupDate()) {
            if (!usableState(backup.getState())) {
                continue;
            }
            List<StateMISDataEntryBackup> rows = history.get(backup.getState().getId());
            if (rows == null) {
                rows = new ArrayList<StateMISDataEntryBackup>();
                history.put(backup.getState().getId(), rows);
            }
            rows.add(backup);
        }
        Map<Long, StateMISDataEntry> currentByState = new HashMap<Long, StateMISDataEntry>();
        for (StateMISDataEntry current : stateMisRepository.findAllWithState()) {
            if (usableState(current.getState())) {
                currentByState.put(current.getState().getId(), current);
            }
        }
        for (Long stateId : unionKeys(currentByState.keySet(), history.keySet())) {
            StateMISDataEntry current = currentByState.get(stateId);
            List<StateMISDataEntryBackup> backups = history.get(stateId);
            State state = current != null ? current.getState() : backups.get(0).getState();
            List<Snap> timeline = new ArrayList<Snap>();
            if (backups != null) {
                for (StateMISDataEntryBackup backup : backups) {
                    timeline.add(new Snap(backup.getBackupDate(), readState(backup)));
                }
            }
            if (current != null) {
                String[] now = readState(current);
                if (timeline.isEmpty() || !Arrays.equals(now, timeline.get(timeline.size() - 1).values)) {
                    LocalDate changedOn = current.getUpdateOnDate() != null
                            ? current.getUpdateOnDate() : current.getCreatedOnDate();
                    timeline.add(new Snap(changedOn, now));
                }
            }
            addNumericDecreases(buckets, state, "State MIS Data Entry", null, null, compare(STATE_QUESTIONS, timeline));
        }
    }

    private void scanIgrMis(Map<Long, DecreaseState> buckets) {
        Map<Long, List<StateRegistrationSystemBackup>> history = new HashMap<Long, List<StateRegistrationSystemBackup>>();
        for (StateRegistrationSystemBackup backup : igrBackupRepository.findAllWithStateOrderByBackupDate()) {
            if (!usableState(backup.getState())) {
                continue;
            }
            List<StateRegistrationSystemBackup> rows = history.get(backup.getState().getId());
            if (rows == null) {
                rows = new ArrayList<StateRegistrationSystemBackup>();
                history.put(backup.getState().getId(), rows);
            }
            rows.add(backup);
        }
        Map<Long, StateRegistrationSystem> currentByState = new HashMap<Long, StateRegistrationSystem>();
        for (StateRegistrationSystem current : igrRepository.findAllWithState()) {
            if (usableState(current.getState())) {
                currentByState.put(current.getState().getId(), current);
            }
        }
        for (Long stateId : unionKeys(currentByState.keySet(), history.keySet())) {
            StateRegistrationSystem current = currentByState.get(stateId);
            List<StateRegistrationSystemBackup> backups = history.get(stateId);
            State state = current != null ? current.getState() : backups.get(0).getState();
            List<Snap> timeline = new ArrayList<Snap>();
            if (backups != null) {
                for (StateRegistrationSystemBackup backup : backups) {
                    timeline.add(new Snap(backup.getBackupDate(), readIgr(backup)));
                }
            }
            if (current != null) {
                String[] now = readIgr(current);
                if (timeline.isEmpty() || !Arrays.equals(now, timeline.get(timeline.size() - 1).values)) {
                    LocalDate changedOn = current.getUpdateOnDate() != null
                            ? current.getUpdateOnDate() : current.getCreatedOnDate();
                    timeline.add(new Snap(changedOn, now));
                }
            }
            addNumericDecreases(buckets, state, "IGR MIS Data Entry", null, null, compare(IGR_QUESTIONS, timeline));
        }
    }

    private void scanDistrictMis(Map<Long, DecreaseState> buckets) {
        Map<Long, List<DistrictMISDataEntryBackup>> history = new HashMap<Long, List<DistrictMISDataEntryBackup>>();
        for (DistrictMISDataEntryBackup backup : districtMisBackupRepository.findAllWithStateOrderByBackupDate()) {
            if (backup.getDistrict() == null || !usableState(backup.getState())) {
                continue;
            }
            List<DistrictMISDataEntryBackup> rows = history.get(backup.getDistrict().getId());
            if (rows == null) {
                rows = new ArrayList<DistrictMISDataEntryBackup>();
                history.put(backup.getDistrict().getId(), rows);
            }
            rows.add(backup);
        }
        Map<Long, DistrictMISDataEntry> currentByDistrict = new HashMap<Long, DistrictMISDataEntry>();
        for (DistrictMISDataEntry current : districtMisRepository.findAllWithStateAndDistrict()) {
            if (current.getDistrict() != null && usableState(current.getState())) {
                currentByDistrict.put(current.getDistrict().getId(), current);
            }
        }
        for (Long districtId : unionKeys(currentByDistrict.keySet(), history.keySet())) {
            DistrictMISDataEntry current = currentByDistrict.get(districtId);
            List<DistrictMISDataEntryBackup> backups = history.get(districtId);
            State state = current != null ? current.getState() : backups.get(0).getState();
            Long savedDistrictId = current != null ? current.getDistrict().getId() : backups.get(0).getDistrict().getId();
            String districtName = current != null ? current.getDistrict().getName() : backups.get(0).getDistrict().getName();
            List<Snap> timeline = new ArrayList<Snap>();
            if (backups != null) {
                for (DistrictMISDataEntryBackup backup : backups) {
                    timeline.add(new Snap(backup.getBackupDate(), readDistrict(backup)));
                }
            }
            if (current != null) {
                String[] now = readDistrict(current);
                if (timeline.isEmpty() || !Arrays.equals(now, timeline.get(timeline.size() - 1).values)) {
                    timeline.add(new Snap(toDate(current.getUpdateOnDate(), current.getCreatedOnDate()), now));
                }
            }
            addNumericDecreases(buckets, state, null, savedDistrictId, districtName, compare(DISTRICT_QUESTIONS, timeline));
        }
    }

    private void addNumericDecreases(Map<Long, DecreaseState> buckets, State state, String componentName,
                                     Long districtId, String districtName, List<Row> rows) {
        if (state == null || rows == null) {
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            BigDecimal current = numeric(row.getCurrentStatus());
            BigDecimal previous = numeric(row.getPreviousStatus());
            if (current == null || previous == null || current.compareTo(previous) >= 0) {
                continue;
            }
            String component = componentName != null ? componentName : districtComponent(i);
            String question = "[" + row.getSerial() + "] " + row.getQuestion();
            DecreaseState bucket = buckets.get(state.getId());
            if (bucket == null) {
                bucket = new DecreaseState(state.getId(), state.getName());
                buckets.put(state.getId(), bucket);
            }
            DecreaseRow decreaseRow = new DecreaseRow(component, question, row.getCurrentStatus(),
                    row.getPreviousStatus(), row.getLastUpdated());
            if (districtId != null) {
                bucket.district(districtId, districtName).rows.add(decreaseRow);
            } else if ("IGR MIS Data Entry".equals(component)) {
                bucket.igrRows.add(decreaseRow);
            } else {
                bucket.stateRows.add(decreaseRow);
            }
        }
    }

    private static String districtComponent(int index) {
        for (int tab = 0; tab < DISTRICT_TAB_FROM.length; tab++) {
            if (index >= DISTRICT_TAB_FROM[tab] && index < DISTRICT_TAB_TO[tab]) {
                return "District MIS Data Entry — " + DISTRICT_TAB_NAMES[tab];
            }
        }
        return "District MIS Data Entry";
    }

    private static BigDecimal numeric(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty() || BLANK.equals(text) || "Yes".equals(text) || "No".equals(text)) {
            return null;
        }
        try {
            return new BigDecimal(text.replace(",", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean usableState(State state) {
        if (state == null || state.getId() == null) {
            return false;
        }
        if (state.getId().longValue() == 999L) {
            return false;
        }
        return state.getLgdCode() == null || state.getLgdCode().intValue() != 999;
    }

    private static List<Long> unionKeys(java.util.Set<Long> left, java.util.Set<Long> right) {
        java.util.Set<Long> keys = new java.util.LinkedHashSet<Long>();
        if (left != null) {
            keys.addAll(left);
        }
        if (right != null) {
            keys.addAll(right);
        }
        return new ArrayList<Long>(keys);
    }

    private State findState(Long stateId) {
        if (stateId == null) {
            return null;
        }
        for (State state : states()) {
            if (state.getId().equals(stateId)) {
                return state;
            }
        }
        return null;
    }

    private List<Row> compare(String[][] questions, List<Snap> timeline) {
        List<Row> rows = new ArrayList<Row>();
        if (timeline.isEmpty()) {
            return rows;
        }
        int count = questions.length;
        boolean[] yesNoField = new boolean[count];
        for (int f = 0; f < count; f++) {
            yesNoField[f] = true;
            for (int i = 0; i < timeline.size(); i++) {
                String value = timeline.get(i).values[f];
                if (!"Yes".equals(value) && !"No".equals(value)) {
                    yesNoField[f] = false;
                    break;
                }
            }
        }
        String[] previous = new String[count];
        LocalDate[] changedOn = new LocalDate[count];
        LocalDate[] yesOn = new LocalDate[count];
        for (int f = 0; f < count; f++) {
            if (yesNoField[f]) {
                previous[f] = "No";
            }
        }
        for (int i = 0; i < timeline.size(); i++) {
            Snap snap = timeline.get(i);
            for (int f = 0; f < count; f++) {
                String before;
                if (i == 0) {
                    before = yesNoField[f] ? "No" : null;
                } else {
                    before = timeline.get(i - 1).values[f];
                }
                if (before == null || snap.values[f].equals(before)) {
                    continue;
                }
                previous[f] = before;
                changedOn[f] = snap.date;
                if ("Yes".equals(snap.values[f])) {
                    yesOn[f] = snap.date;
                }
            }
        }
        String[] latest = timeline.get(timeline.size() - 1).values;
        for (int f = 0; f < count; f++) {
            if (previous[f] == null && changedOn[f] == null && !BLANK.equals(latest[f])) {
                for (int i = 0; i < timeline.size(); i++) {
                    Snap snap = timeline.get(i);
                    if (latest[f].equals(snap.values[f]) && snap.date != null) {
                        changedOn[f] = snap.date;
                        break;
                    }
                }
            }
        }
        for (int f = 0; f < count; f++) {
            String previousStatus = previous[f] == null ? BLANK : previous[f];
            if (previous[f] == null && defaultZeroPrevious(questions[f][0], questions)) {
                previousStatus = "0";
            }
            LocalDate date = changedOn[f];
            if (yesNoField[f] && "Yes".equals(previousStatus) && yesOn[f] != null) {
                date = yesOn[f];
            }
            String lastUpdated = date == null ? BLANK : date.format(DISPLAY);
            rows.add(new Row(questions[f][0], questions[f][1], latest[f], previousStatus, lastUpdated));
        }
        return rows;
    }

    private String[] readState(StateMISDataEntry entry) {
        return new String[] {
                text(entry.getStateWebsiteUrl()),
                yesNo(entry.getMobileAppAvailable()),
                text(entry.getMobileAppName()),
                text(entry.getCadastralMapsPortalUrl()),
                yesNo(entry.getRorAvailableOnline()),
                yesNo(entry.getDigitallySignedRorAvailable()),
                yesNo(entry.getDigitallySignedRorLegallyValid()),
                yesNo(entry.getOnlineMutationFacility()),
                yesNo(entry.getLandRecordsOnlineFromRegistrationSystem()),
                yesNo(entry.getAutoTriggerMutation()),
                yesNo(entry.getAutoMutationFacility()),
                yesNo(entry.getERCMSAvailable()),
                text(entry.getERCMSNameUrl()),
                number(entry.getTotalRevenueCourts()),
                number(entry.getComputerizedRevenueCourts()),
                yesNo(entry.getAffidavitFilingOnline()),
                yesNo(entry.getCauseListGenerationOnline()),
                yesNo(entry.getNoticeToDefendantsOnline()),
                yesNo(entry.getCounterAffidavitFilingOnline()),
                yesNo(entry.getProceedingsTypingDirectlyOnline()),
                yesNo(entry.getUploadingRevenueCourtOrdersOnline()),
                yesNo(entry.getLandRecordsOnlineFromRevenueCourtSystem()),
                yesNo(entry.getRevenueCourtProceedingsPaperless()),
                yesNo(entry.getLandRecordsOnlineForCivilCourts()),
                yesNo(entry.getCaseFilingRedFlaggedInLandRecordsFromCivilCourts()),
                yesNo(entry.getCaseFilingRedFlaggedInLandRecords()),
                yesNo(entry.getBankRedFlagMortgageInLandRecords()),
                number(entry.getDistrictsWithBankRedFlagMortgage()),
                number(entry.getBankBranchesWithRedFlagMortgage())
        };
    }

    private String[] readState(StateMISDataEntryBackup entry) {
        return new String[] {
                text(entry.getStateWebsiteUrl()),
                yesNo(entry.getMobileAppAvailable()),
                text(entry.getMobileAppName()),
                text(entry.getCadastralMapsPortalUrl()),
                yesNo(entry.getRorAvailableOnline()),
                yesNo(entry.getDigitallySignedRorAvailable()),
                yesNo(entry.getDigitallySignedRorLegallyValid()),
                yesNo(entry.getOnlineMutationFacility()),
                yesNo(entry.getLandRecordsOnlineFromRegistrationSystem()),
                yesNo(entry.getAutoTriggerMutation()),
                yesNo(entry.getAutoMutationFacility()),
                yesNo(entry.getERCMSAvailable()),
                text(entry.getERCMSNameUrl()),
                number(entry.getTotalRevenueCourts()),
                number(entry.getComputerizedRevenueCourts()),
                yesNo(entry.getAffidavitFilingOnline()),
                yesNo(entry.getCauseListGenerationOnline()),
                yesNo(entry.getNoticeToDefendantsOnline()),
                yesNo(entry.getCounterAffidavitFilingOnline()),
                yesNo(entry.getProceedingsTypingDirectlyOnline()),
                yesNo(entry.getUploadingRevenueCourtOrdersOnline()),
                yesNo(entry.getLandRecordsOnlineFromRevenueCourtSystem()),
                yesNo(entry.getRevenueCourtProceedingsPaperless()),
                yesNo(entry.getLandRecordsOnlineForCivilCourts()),
                yesNo(entry.getCaseFilingRedFlaggedInLandRecordsFromCivilCourts()),
                yesNo(entry.getCaseFilingRedFlaggedInLandRecords()),
                yesNo(entry.getBankRedFlagMortgageInLandRecords()),
                number(entry.getDistrictsWithBankRedFlagMortgage()),
                number(entry.getBankBranchesWithRedFlagMortgage())
        };
    }

    private String[] readIgr(StateRegistrationSystem entry) {
        return new String[] {
                number(entry.getNumberOfSROsInState()),
                number(entry.getNumberOfSROsUsingOnlineRegistration()),
                display(entry.getLegacyRecordsAvailableFromYearSRO()),
                display(entry.getLegacyRecordsAvailableFromYearPublic()),
                yesNo(entry.getStandardDeedTemplatesAvailable()),
                yesNo(entry.getCircleRatesVisibleToPublic()),
                yesNo(entry.getAutomaticFeeCalculation()),
                yesNo(entry.getIntegrationWithEStampSystem()),
                yesNo(entry.getRefundOptionAvailable()),
                yesNo(entry.getUploadSupportingDocumentsOption()),
                yesNo(entry.getOnlineVerificationOfDocuments()),
                yesNo(entry.getSignaturesObtainedDigitally()),
                yesNo(entry.getDigitalSignatureEnabledForSRO()),
                yesNo(entry.getEKYCOptionAvailable()),
                yesNo(entry.getVideoConferencingOptionAvailable()),
                yesNo(entry.getHomeVisitModuleAvailable()),
                yesNo(entry.getAutomaticEmailNotifications()),
                yesNo(entry.getDigitalFormatRegisteredDocuments()),
                yesNo(entry.getOnlineGrievanceRedressalSystem()),
                yesNo(entry.getFetchPropertyDetailsFromLandRecords()),
                number(entry.getNumberOfSROsIntegratedWithLandRecords()),
                yesNo(entry.getAutoTriggerMutationAvailable()),
                yesNo(entry.getRevenueCourtCaseRedFlagged()),
                yesNo(entry.getMaskingSensitiveDetailsInRegisteredDeeds()),
                yesNo(entry.getStoreDocumentsInDigilocker())
        };
    }

    private String[] readIgr(StateRegistrationSystemBackup entry) {
        return new String[] {
                number(entry.getNumberOfSROsInState()),
                number(entry.getNumberOfSROsUsingOnlineRegistration()),
                display(entry.getLegacyRecordsAvailableFromYearSRO()),
                display(entry.getLegacyRecordsAvailableFromYearPublic()),
                yesNo(entry.getStandardDeedTemplatesAvailable()),
                yesNo(entry.getCircleRatesVisibleToPublic()),
                yesNo(entry.getAutomaticFeeCalculation()),
                yesNo(entry.getIntegrationWithEStampSystem()),
                yesNo(entry.getRefundOptionAvailable()),
                yesNo(entry.getUploadSupportingDocumentsOption()),
                yesNo(entry.getOnlineVerificationOfDocuments()),
                yesNo(entry.getSignaturesObtainedDigitally()),
                yesNo(entry.getDigitalSignatureEnabledForSRO()),
                yesNo(entry.getEKYCOptionAvailable()),
                yesNo(entry.getVideoConferencingOptionAvailable()),
                yesNo(entry.getHomeVisitModuleAvailable()),
                yesNo(entry.getAutomaticEmailNotifications()),
                yesNo(entry.getDigitalFormatRegisteredDocuments()),
                yesNo(entry.getOnlineGrievanceRedressalSystem()),
                yesNo(entry.getFetchPropertyDetailsFromLandRecords()),
                number(entry.getNumberOfSROsIntegratedWithLandRecords()),
                yesNo(entry.getAutoTriggerMutationAvailable()),
                yesNo(entry.getRevenueCourtCaseRedFlagged()),
                yesNo(entry.getMaskingSensitiveDetailsInRegisteredDeeds()),
                yesNo(entry.getStoreDocumentsInDigilocker())
        };
    }

    private String[] readDistrict(DistrictMISDataEntry entry) {
        return districtValues(
                entry.getTotalTehsils(), entry.getTotalVillages(),
                entry.getVillagesComputerizationCompleted(), entry.getTotalRoR(), entry.getRorComputerized(),
                entry.getRorWithCadastralMap(), entry.getTotalLandOwners(), entry.getGenderBasedLandOwnership(),
                entry.getTotalMaleLandOwners(), entry.getTotalFemaleLandOwners(),
                entry.getTotalCadastralMaps(), entry.getTotalDamagedMissingMaps(), entry.getDigitizedCadastralMaps(),
                entry.getTotalFMBs(), entry.getDigitizedFMBs(), entry.getTotalTippans(), entry.getDigitizedTippans(),
                entry.getVillagesLinkedWithRoR(), entry.getVillagesUpdatedBasedOnMutation(),
                entry.getVillagesUpdatedCurrentOwnershipAsOnDate(),
                entry.getMapsUpdatedBasedOnMutation(), entry.getMapsUpdatePeriod(),
                entry.getVillagesGeoreferenced(), entry.getGeoreferencedMaps(), entry.getTotalLandParcels(),
                entry.getGeoreferencedLandParcels(), entry.getVillagesWithULIPN(), entry.getLandParcelsWithULIPN(),
                entry.getMrrSanctioned(), entry.getMrrCompleted(),
                entry.getTotalRuralRevenueArea(), entry.getAreaSanctionedForSurvey(),
                entry.getVillagesDroneFlyingCompleted(), entry.getAreaDroneFlyingCompleted(),
                entry.getVillagesMap1Generated(), entry.getAreaMap1Generated(),
                entry.getVillagesDraftMapPublished(), entry.getAreaDraftMapPublished(),
                entry.getVillagesFinalPromulgationDone(), entry.getAreaFinalPromulgationDone(),
                entry.getVillagesSurveySanctionNotStarted(),
                entry.getAreaSurveySanctionNotStarted(),
                entry.getTotalRevenueCourts(), entry.getRevenueCourtsComputerized(),
                entry.getVillagesWithRoRLinkedAadhaar(), entry.getVillagesWith100PercentRoRLinkedAadhaar(),
                entry.getRorLinkedWithAadhaar(), entry.getRorLinkedWithMobileNumber(), entry.getRorLinkedWithAddress(),
                entry.getLandOwnersAadhar(), entry.getLandOwnersLinkedWithMobile(), entry.getLandOwnersLinkedWithAddress(),
                entry.getLegacyTotalPages(), entry.getLegacyDigitisedStateFundsPages(),
                entry.getLegacyDigitisedDilrmpFundsPages(), entry.getLegacyTotalDigitisedPages(),
                entry.getLegacyDigitisedUptoYear(),
                entry.getRevenueLegacyTotalPages(), entry.getRevenueLegacyDigitisedStateFundsPages(),
                entry.getRevenueLegacyDigitisedDilrmpFundsPages(), entry.getRevenueLegacyDigitisedUptoYear(),
                entry.getTotalSRO(), entry.getSroComputerized(),
                entry.getSrosModernisedStateFunds(), entry.getSrosModernisedDilrmpFunds());
    }

    private String[] readDistrict(DistrictMISDataEntryBackup entry) {
        return districtValues(
                entry.getTotalTehsils(), entry.getTotalVillages(),
                entry.getVillagesComputerizationCompleted(), entry.getTotalRoR(), entry.getRorComputerized(),
                entry.getRorWithCadastralMap(), entry.getTotalLandOwners(), entry.getGenderBasedLandOwnership(),
                entry.getTotalMaleLandOwners(), entry.getTotalFemaleLandOwners(),
                entry.getTotalCadastralMaps(), entry.getTotalDamagedMissingMaps(), entry.getDigitizedCadastralMaps(),
                entry.getTotalFMBs(), entry.getDigitizedFMBs(), entry.getTotalTippans(), entry.getDigitizedTippans(),
                entry.getVillagesLinkedWithRoR(), entry.getVillagesUpdatedBasedOnMutation(),
                entry.getVillagesUpdatedCurrentOwnershipAsOnDate(),
                entry.getMapsUpdatedBasedOnMutation(), entry.getMapsUpdatePeriod(),
                entry.getVillagesGeoreferenced(), entry.getGeoreferencedMaps(), entry.getTotalLandParcels(),
                entry.getGeoreferencedLandParcels(), entry.getVillagesWithULIPN(), entry.getLandParcelsWithULIPN(),
                entry.getMrrSanctioned(), entry.getMrrCompleted(),
                entry.getTotalRuralRevenueArea(), entry.getAreaSanctionedForSurvey(),
                entry.getVillagesDroneFlyingCompleted(), entry.getAreaDroneFlyingCompleted(),
                entry.getVillagesMap1Generated(), entry.getAreaMap1Generated(),
                entry.getVillagesDraftMapPublished(), entry.getAreaDraftMapPublished(),
                entry.getVillagesFinalPromulgationDone(), entry.getAreaFinalPromulgationDone(),
                entry.getVillagesSurveySanctionNotStarted(),
                entry.getAreaSurveySanctionNotStarted(),
                entry.getTotalRevenueCourts(), entry.getRevenueCourtsComputerized(),
                entry.getVillagesWithRoRLinkedAadhaar(), entry.getVillagesWith100PercentRoRLinkedAadhaar(),
                entry.getRorLinkedWithAadhaar(), entry.getRorLinkedWithMobileNumber(), entry.getRorLinkedWithAddress(),
                entry.getLandOwnersAadhar(), entry.getLandOwnersLinkedWithMobile(), entry.getLandOwnersLinkedWithAddress(),
                entry.getLegacyTotalPages(), entry.getLegacyDigitisedStateFundsPages(),
                entry.getLegacyDigitisedDilrmpFundsPages(), entry.getLegacyTotalDigitisedPages(),
                entry.getLegacyDigitisedUptoYear(),
                entry.getRevenueLegacyTotalPages(), entry.getRevenueLegacyDigitisedStateFundsPages(),
                entry.getRevenueLegacyDigitisedDilrmpFundsPages(), entry.getRevenueLegacyDigitisedUptoYear(),
                entry.getTotalSRO(), entry.getSroComputerized(),
                entry.getSrosModernisedStateFunds(), entry.getSrosModernisedDilrmpFunds());
    }

    private String[] districtValues(
            Integer totalTehsils, Integer totalVillages,
            Integer villagesComputerizationCompleted, Integer totalRoR, Integer rorComputerized,
            Integer rorWithCadastralMap, Integer totalLandOwners, Boolean genderBasedLandOwnership,
            Integer totalMaleLandOwners, Integer totalFemaleLandOwners,
            Integer totalCadastralMaps, Integer totalDamagedMissingMaps, Integer digitizedCadastralMaps,
            Integer totalFMBs, Integer digitizedFMBs, Integer totalTippans, Integer digitizedTippans,
            Integer villagesLinkedWithRoR, Integer villagesUpdatedBasedOnMutation,
            Integer villagesUpdatedCurrentOwnershipAsOnDate,
            Boolean mapsUpdatedBasedOnMutation, java.util.Date mapsUpdatePeriod,
            Integer villagesGeoreferenced, Integer georeferencedMaps, Integer totalLandParcels,
            Integer georeferencedLandParcels, Integer villagesWithULIPN, Integer landParcelsWithULIPN,
            Integer mrrSanctioned, Integer mrrCompleted,
            Double totalRuralRevenueArea, Double areaSanctionedForSurvey,
            Integer villagesDroneFlyingCompleted, Double areaDroneFlyingCompleted,
            Integer villagesMap1Generated, Double areaMap1Generated,
            Integer villagesDraftMapPublished, Double areaDraftMapPublished,
            Integer villagesFinalPromulgationDone, Double areaFinalPromulgationDone,
            Integer villagesSurveySanctionNotStarted,
            Double areaSurveySanctionNotStarted,
            Integer totalRevenueCourts, Integer revenueCourtsComputerized,
            Integer villagesWithRoRLinkedAadhaar, Integer villagesWith100PercentRoRLinkedAadhaar,
            Integer rorLinkedWithAadhaar, Integer rorLinkedWithMobileNumber, Integer rorLinkedWithAddress,
            Integer landOwnersAadhar, Integer landOwnersLinkedWithMobile, Integer landOwnersLinkedWithAddress,
            Integer legacyTotalPages, Integer legacyDigitisedStateFundsPages,
            Integer legacyDigitisedDilrmpFundsPages, Integer legacyTotalDigitisedPages, Integer legacyDigitisedUptoYear,
            Integer revenueLegacyTotalPages, Integer revenueLegacyDigitisedStateFundsPages,
            Integer revenueLegacyDigitisedDilrmpFundsPages, Integer revenueLegacyDigitisedUptoYear,
            Integer totalSRO, Integer sroComputerized,
            Integer srosModernisedStateFunds, Integer srosModernisedDilrmpFunds) {
        return new String[] {
                number(totalTehsils), number(totalVillages),
                number(villagesComputerizationCompleted), number(totalRoR), number(rorComputerized),
                number(rorWithCadastralMap), number(totalLandOwners), yesNo(genderBasedLandOwnership),
                number(totalMaleLandOwners), number(totalFemaleLandOwners),
                number(totalCadastralMaps), number(totalDamagedMissingMaps), number(digitizedCadastralMaps),
                number(totalFMBs), number(digitizedFMBs), number(totalTippans), number(digitizedTippans),
                number(villagesLinkedWithRoR), number(villagesUpdatedBasedOnMutation),
                number(villagesUpdatedCurrentOwnershipAsOnDate),
                mapsAnswer(mapsUpdatedBasedOnMutation), display(mapsUpdatePeriod),
                number(villagesGeoreferenced), number(georeferencedMaps), number(totalLandParcels),
                number(georeferencedLandParcels), number(villagesWithULIPN), number(landParcelsWithULIPN),
                number(mrrSanctioned), number(mrrCompleted),
                decimal(totalRuralRevenueArea), decimal(areaSanctionedForSurvey),
                number(villagesDroneFlyingCompleted), decimal(areaDroneFlyingCompleted),
                number(villagesMap1Generated), decimal(areaMap1Generated),
                number(villagesDraftMapPublished), decimal(areaDraftMapPublished),
                number(villagesFinalPromulgationDone), decimal(areaFinalPromulgationDone),
                number(villagesSurveySanctionNotStarted),
                decimal(areaSurveySanctionNotStarted),
                number(totalRevenueCourts), number(revenueCourtsComputerized),
                number(villagesWithRoRLinkedAadhaar), number(villagesWith100PercentRoRLinkedAadhaar),
                number(rorLinkedWithAadhaar), number(rorLinkedWithMobileNumber), number(rorLinkedWithAddress),
                number(landOwnersAadhar), number(landOwnersLinkedWithMobile), number(landOwnersLinkedWithAddress),
                number(legacyTotalPages), number(legacyDigitisedStateFundsPages),
                number(legacyDigitisedDilrmpFundsPages), number(legacyTotalDigitisedPages), number(legacyDigitisedUptoYear),
                number(revenueLegacyTotalPages), number(revenueLegacyDigitisedStateFundsPages),
                number(revenueLegacyDigitisedDilrmpFundsPages), number(revenueLegacyDigitisedUptoYear),
                number(totalSRO), number(sroComputerized),
                number(srosModernisedStateFunds), number(srosModernisedDilrmpFunds)
        };
    }

    private static boolean defaultZeroPrevious(String serial, String[][] questions) {
        if (questions != IGR_QUESTIONS) {
            return false;
        }
        return "1".equals(serial) || "2".equals(serial) || "21".equals(serial);
    }

    private static String yesNo(Boolean value) {
        return Boolean.TRUE.equals(value) ? "Yes" : "No";
    }

    private static String number(Integer value) {
        return value == null ? "0" : groupIndian(String.valueOf(value));
    }

    private static String decimal(Double value) {
        if (value == null) {
            return "0";
        }
        return groupIndian(BigDecimal.valueOf(value).stripTrailingZeros().toPlainString());
    }

    /** Indian grouping: 656251 becomes 6,56,251. The fractional part is left as entered. */
    private static String groupIndian(String plain) {
        if (plain == null || plain.isEmpty()) {
            return plain;
        }
        String sign = "";
        String body = plain;
        if (body.charAt(0) == '-') {
            sign = "-";
            body = body.substring(1);
        }
        String fraction = "";
        int dot = body.indexOf('.');
        if (dot >= 0) {
            fraction = body.substring(dot);
            body = body.substring(0, dot);
        }
        if (body.length() <= 3) {
            return sign + body + fraction;
        }
        String lastThree = body.substring(body.length() - 3);
        String head = body.substring(0, body.length() - 3);
        StringBuilder grouped = new StringBuilder();
        int remainder = head.length() % 2;
        if (remainder > 0) {
            grouped.append(head, 0, remainder);
        }
        for (int i = remainder; i < head.length(); i += 2) {
            if (grouped.length() > 0) {
                grouped.append(',');
            }
            grouped.append(head, i, i + 2);
        }
        return sign + grouped + ',' + lastThree + fraction;
    }

    /** The district form stores Yes as false and No as true for this question. */
    private static String mapsAnswer(Boolean value) {
        return Boolean.FALSE.equals(value) ? "Yes" : "No";
    }

    private static String text(String value) {
        if (value == null || value.trim().isEmpty()) {
            return BLANK;
        }
        return value.trim();
    }

    private static String display(Object value) {
        if (value == null) {
            return BLANK;
        }
        if (value instanceof LocalDate) {
            return ((LocalDate) value).format(DISPLAY);
        }
        if (value instanceof Date) {
            return ((Date) value).toLocalDate().format(DISPLAY);
        }
        if (value instanceof java.util.Date) {
            return new Date(((java.util.Date) value).getTime()).toLocalDate().format(DISPLAY);
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? BLANK : text;
    }

    @Getter
    public static class Report {
        private final String stateName;
        private final String districtName;
        private final boolean hasData;
        private final List<Row> rows;
        private final List<Component> components;

        public Report(String stateName, boolean hasData, List<Row> rows) {
            this(stateName, "", hasData, rows, null);
        }

        public Report(String stateName, String districtName, boolean hasData, List<Row> rows, List<Component> components) {
            this.stateName = stateName;
            this.districtName = districtName;
            this.hasData = hasData;
            this.rows = rows;
            this.components = components;
        }

        public static Report empty() {
            return new Report("", false, new ArrayList<Row>());
        }
    }

    @Getter
    public static class Component {
        private final String id;
        private final String name;
        private final List<Row> rows;

        public Component(String id, String name, List<Row> rows) {
            this.id = id;
            this.name = name;
            this.rows = rows;
        }
    }

    @Getter
    public static class DecreaseState {
        private final Long stateId;
        private final String stateName;
        private final List<DecreaseRow> stateRows = new ArrayList<DecreaseRow>();
        private final List<DecreaseRow> igrRows = new ArrayList<DecreaseRow>();
        private final List<DecreaseDistrict> districts = new ArrayList<DecreaseDistrict>();

        public DecreaseState(Long stateId, String stateName) {
            this.stateId = stateId;
            this.stateName = stateName;
        }

        public int getQuestionCount() {
            int count = stateRows.size() + igrRows.size();
            for (DecreaseDistrict district : districts) {
                count += district.rows.size();
            }
            return count;
        }

        private DecreaseDistrict district(Long districtId, String districtName) {
            for (DecreaseDistrict district : districts) {
                if (district.districtId.equals(districtId)) {
                    return district;
                }
            }
            DecreaseDistrict created = new DecreaseDistrict(districtId, districtName);
            districts.add(created);
            return created;
        }
    }

    @Getter
    public static class DecreaseDistrict {
        private final Long districtId;
        private final String districtName;
        private final List<DecreaseRow> rows = new ArrayList<DecreaseRow>();

        public DecreaseDistrict(Long districtId, String districtName) {
            this.districtId = districtId;
            this.districtName = districtName;
        }
    }

    @Getter
    public static class DecreaseRow {
        private final String componentName;
        private final String question;
        private final String currentStatus;
        private final String previousStatus;
        private final String lastUpdated;

        public DecreaseRow(String componentName, String question, String currentStatus,
                           String previousStatus, String lastUpdated) {
            this.componentName = componentName;
            this.question = question;
            this.currentStatus = currentStatus;
            this.previousStatus = previousStatus;
            this.lastUpdated = lastUpdated;
        }
    }

    @Getter
    public static class Row {
        private final String serial;
        private final String question;
        private final String currentStatus;
        private final String previousStatus;
        private final String lastUpdated;

        public Row(String serial, String question, String currentStatus, String previousStatus, String lastUpdated) {
            this.serial = serial;
            this.question = question;
            this.currentStatus = currentStatus;
            this.previousStatus = previousStatus;
            this.lastUpdated = lastUpdated;
        }
    }

    private static final class Snap {
        private final LocalDate date;
        private final String[] values;

        private Snap(LocalDate date, String[] values) {
            this.date = date;
            this.values = values;
        }
    }

    private static final String[][] STATE_QUESTIONS = {
            {"1", "Name of the State website (URL) where online RoR/ Land Records are available"},
            {"2", "Whether Mobile Application for accessing online RoR/Land Records is available"},
            {"3", "If yes, Name of Mobile Application"},
            {"4", "Name and URL of Cadastral Maps portal/ link"},
            {"5", "Are RoRs available online for public to download"},
            {"6", "Are digitally signed RoRs available online for public"},
            {"7", "Are digitally signed RoRs legally valid in the State"},
            {"8", "Is online facility available in the State to apply for mutation"},
            {"9", "Can Land Records be checked online from Registration System"},
            {"10", "Is facility of auto-trigger mutation available in the State"},
            {"11", "Whether Auto-Mutation Facility Available"},
            {"12", "Whether e-Revenue Court Management System is available"},
            {"13", "If yes, Name and URL of e-RCMS"},
            {"14", "Total number of Revenue Courts in the State"},
            {"15", "Of this, number of Revenue Courts computerized"},
            {"16 (i)", "Have the below mentioned Processes of Revenue Courts been made online? Filing of affidavits and attached documents"},
            {"16 (ii)", "Generation of Cause list"},
            {"16 (iii)", "Notice to defendants (intimation through email/ mobile/ whatsapp messages)"},
            {"16 (iv)", "Filing of counter affidavits and attached documents"},
            {"16 (v)", "Proceedings (Typing directly into the System and not merely by scanning the print outs)"},
            {"16 (vi)", "Uploading Revenue Court orders/ proceedings on the web portal and/or send by email/mobile/whatsapp messages"},
            {"16 (vii)", "Is filing of a case mentioned/ red-flagged in the Land Records System directly from the Revenue Court System"},
            {"16 (viii)", "Can Land Records be checked online from Revenue Court System"},
            {"17", "Has the Revenue Court proceedings been made completely paperless or is option"},
            {"18", "Can Land Records be checked online by Civil Courts (through eCourts System)"},
            {"18 (i)", "If yes, is filing of a case in civil courts mentioned/ red-flagged in the Land Records System directly from the e-Courts System"},
            {"19", "Is there a provision for banks to directly mark \"Mortgage\" in the Land Records System"},
            {"19 (i)", "If yes, in how many districts"},
            {"19 (ii)", "And, in how many bank branches"}
    };

    private static final String[][] IGR_QUESTIONS = {
            {"1", "Number of SROs in the State"},
            {"2", "Number of SROs using online registration application"},
            {"3", "Year from which Legacy Records digitized and available for search by SRO official"},
            {"4", "Year from which Legacy Records digitized and available for search by public"},
            {"5", "Are standard deed templates available in Registration System with option to customize/ generate auto-deeds"},
            {"6", "Are circle rates made visible to public on Registration System"},
            {"7", "Is fee calculation done automatically by Registration System once property details are filled"},
            {"8", "Is Registration System integrated with e-Stamp System to make online payment"},
            {"9", "Is option available for refund of paid fees directly into bank account of party, if registration is not proceeded with"},
            {"10", "Is option available in Registration System to upload supporting documents"},
            {"11", "Is facility of online verification of documents available in Registration System"},
            {"12", "Are signatures obtained from parties (and witnesses) through digital pen and pad or is it taken physically on paper"},
            {"13", "Is digital signature enabled in Registration System for SRO"},
            {"14", "Is option of e-KYC available in Registration System"},
            {"15", "Is option available in Registration System for video-conferencing with parties"},
            {"16", "Is Home Visit module available in Registration System"},
            {"17", "Are email/ messages sent automatically to parties regarding important events in the registration process"},
            {"18", "Are registered documents sent automatically in digital format (portal/ email/ WhatsApp) to parties concerned"},
            {"19", "Is there a provision for an online Grievance redressal system in the Registration System"},
            {"20", "Is the option available in Registration System to fetch property details from Land Records System (with system-generated proof)"},
            {"21", "Number of SROs integrated with Land Records"},
            {"22", "Does the Registration System have the facility of auto-trigger mutation (in specific cases)"},
            {"23", "Is pendency of revenue court case mentioned/ red-flagged in the Registration System (automatically from RCCMS software)"},
            {"24", "Are Aadhaar, PAN, and fingerprint details masked on the Registered Deeds in the System during storage (implementation of AI Nibhrit solution)"},
            {"25", "Is there a facility to store Registered documents in Digilocker"}
    };

    private static final String[] DISTRICT_TAB_IDS = {
            "tehsils", "clr", "map", "mrr", "survey", "ercms", "aadhaar", "legacy", "revenue", "sro"
    };
    private static final String[] DISTRICT_TAB_NAMES = {
            "District/Tehsils/Villages",
            "CLR",
            "Map Digitization",
            "MRR",
            "Survey",
            "e-RCMS",
            "Aadhaar Linkage",
            "Legacy Digitization",
            "Legacy Revenue Records",
            "SRO Modernization"
    };
    private static final int[] DISTRICT_TAB_FROM = {0, 2, 10, 27, 29, 38, 40, 48, 53, 57};
    private static final int[] DISTRICT_TAB_TO = {2, 10, 27, 29, 38, 40, 48, 53, 57, 61};

    private static final String[][] DISTRICT_QUESTIONS = {
            {"2", "Total number of Tehsils"},
            {"3", "Total number of Villages"},
            {"4", "Number of Villages where computerization of Land Records Completed [RoR Data Entry as of Previous Settlement (100% checked and frozen)]"},
            {"5", "Total number of Record of Rights (RoR)"},
            {"6", "Number of RoR Computerized"},
            {"6.1", "Number of RoR Linked with Cadastral Map"},
            {"7", "Total number of land owners"},
            {"8", "Whether gender-based land ownership is maintained in Land Records software"},
            {"9", "Total number of Male land owners"},
            {"10", "Total number of Female land owners"},
            {"11", "Total number of Cadastral Maps"},
            {"11.1", "Total Damaged/Missing Maps"},
            {"12", "Number of Digitized Cadastral Maps"},
            {"13", "Total number of FMBs"},
            {"14", "Number of Digitized FMBs (not merely scanned)"},
            {"15", "Total number of Tippans"},
            {"16", "Number of Digitized Tippans (not merely scanned)"},
            {"17", "Number of Villages where Cadastral Maps/ FMBs/ Tippans Linked with RoR"},
            {"18", "No. of Villages Where Cadastral Maps / FMBs / Tippans updated and Showing current Ownership"},
            {"19", "No. of Villages Where Cadastral Maps / FMBs / Tippans Have Been Updated to Reflect Current Ownership as on Date"},
            {"18 (b)", "Are Cadastral Maps/ FMBs/ Tippans updated based on Mutation orders and reflect current ownership"},
            {"19 (a)", "If not, what is the period up to which the maps/ FMBs/ Tippans have been updated including sub-division"},
            {"20", "Number of Villages where Cadastral Maps/ FMBs/ Tippans are Geo-Referenced"},
            {"21", "Number of Geo-Referenced Cadastral Maps/ FMBs/ Tippans"},
            {"22", "Total number of Land Parcels"},
            {"23", "Number of Geo-Referenced Land Parcels"},
            {"24", "Number of Villages where ULPIN has been assigned"},
            {"25", "Number of Land Parcels to which ULPIN has been assigned"},
            {"26", "Number of MRR Sanctioned"},
            {"27", "Number of MRR Completed"},
            {"28", "Total Rural Revenue Area (Sq.Km)"},
            {"29", "Area Sanctioned for Survey/Re-survey (Sq.Km.)"},
            {"30", "Number of villages where drone flying completed"},
            {"31", "Area of villages where drone flying completed (Sq. Km)"},
            {"32", "Number of villages where Map 1 is generated"},
            {"32(a)", "Area of villages where Map 1 is generated (Sq. Km)"},
            {"33", "Number of villages where draft map is published and objections invites"},
            {"33(a)", "Area of villages where draft map is published and objections invited (Sq. Km)"},
            {"34", "Number of villages where final Promulgation done"},
            {"34(a)", "Area of villages where final promulgation is done (Sq. Km)"},
            {"35", "Number of villages where survey is sanctioned but not yet started"},
            {"36", "Area of villages where survey is sanctioned but not yet started (Sq. Km)"},
            {"37", "Total number of Revenue Courts"},
            {"38", "Number of Revenue Courts computerized/online"},
            {"39", "Number of Villages where at least 1 RoR linked with Aadhaar"},
            {"40", "Number of Villages where 100% RoR linked with Aadhaar"},
            {"41", "Number of RoR linked with Aadhaar"},
            {"42", "Number of RoR linked with Mobile Number"},
            {"43", "Number of RoR linked with Address"},
            {"44", "Number of Land owners linked with Aadhaar"},
            {"45", "Number of Land owners linked with Mobile Number"},
            {"46", "Number of Land owners linked with Address"},
            {"47", "Total no. of Legacy Registered Documents (No. of Pages)"},
            {"48", "Total no. of Legacy Registered Documents digitized from State/UT funds (No. of Pages)"},
            {"49", "Total no. of Legacy Registered Documents completed from sanctioned funds under DILRMP (No. of Pages)"},
            {"50", "Total Legacy Registered Documents Digitized (No. of Pages)"},
            {"51", "Year up to which Legacy Registered Documents digitized (YYYY)"},
            {"52", "Total no. of Legacy Revenue Records (No. of Pages)"},
            {"53", "Total no. of Legacy Revenue Records digitized from State/UT funds (No. of Pages)"},
            {"54", "Total no. of Legacy Revenue Records completed from sanctioned funds under DILRMP (No. of Pages)"},
            {"55", "Year upto which legacy revenue record digitized (YYYY)"},
            {"1", "Total number of SROs in the District"},
            {"2", "Number of SROs using online registration application (Computerized)"},
            {"3", "Total SROs Modernized from State/UT funds/PPP model on lines of Passport Seva Kendra"},
            {"4", "Total SROs Modernized from DILRMP funds on lines of Passport Seva Kendra"}
    };
}
