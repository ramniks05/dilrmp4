package in.gov.dilrmp.services.dolr;

import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.repositories.administrativeBoundry.DistrictRepositry;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Physical progress of every component between two dates, State-wise, District-wise or for one District.
 * District values as on a past date are the latest nightly backup on or before that date
 * (or the current entry when the district was last updated before the date and has no backup);
 * for today the live data entry is used. State and national figures are sums of their districts.
 */
@Service
public class ProgressBetweenDatesService {

    public static final String ALL = "ALL";

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    /** Expressions are fixed SQL fragments (never user input); live and backup tables name some columns differently. */
    private static final List<ComponentDef> COMPONENTS = List.of(
            new ComponentDef("CLR", "Computerization of Land Records (CLR)", List.of(
                    ind("Villages with CLR completed", "villages_computerization_completed"),
                    ind("Total RoRs", "total_ror"),
                    ind("RoRs computerized", "ror_computerized"))),
            new ComponentDef("MAP", "Digitization of Cadastral Maps", List.of(
                    ind("Total cadastral maps", "total_cadastral_maps"),
                    ind("Cadastral maps digitized", "digitized_cadastral_maps"),
                    ind("Villages with Cadastral Maps / FMBs / Tippans linked to RoR", "villages_linked_with_ror"),
                    ind("Villages geo-referenced", "villages_georeferenced"),
                    ind("Total land parcels", "total_land_parcels"),
                    ind("Land parcels with ULPIN", "land_parcels_with_ulipn", "land_parcels_withulipn", false))),
            new ComponentDef("SURVEY", "Survey / Re-survey", List.of(
                    ind("Villages with drone flying completed", "villages_drone_flying_completed"),
                    ind("Area with drone flying completed (Sq.Km.)", "area_drone_flying_completed",
                            "area_drone_flying_completed", true),
                    ind("Villages with final promulgation done", "villages_final_promulgation_done"))),
            new ComponentDef("MRR", "Modern Record Rooms (MRR)", List.of(
                    ind("MRRs sanctioned", "mrr_sanctioned"),
                    ind("MRRs completed", "mrr_completed"))),
            new ComponentDef("SRO", "Computerization of Registration (SRO)", List.of(
                    ind("Total SROs", "total_sro", "totalsro", false),
                    ind("SROs computerized", "sro_computerized"),
                    ind("SROs integrated with land records", "sro_lr", "srolr", false))),
            new ComponentDef("RCMS", "Revenue Court Case Management (e-RCMS)", List.of(
                    ind("Total revenue courts", "total_revenue_courts"),
                    ind("Revenue courts computerized", "revenue_courts_computerized"))),
            new ComponentDef("AADHAAR", "Aadhaar Linkage with RoR", List.of(
                    ind("Villages with RoRs linked to Aadhaar", "villages_with_ror_linked_aadhaar",
                            "villages_with_rorlinked_aadhaar", false),
                    ind("RoRs linked with Aadhaar", "ror_linked_with_aadhaar"),
                    ind("RoRs linked with mobile number", "ror_linked_with_mobile_number"))),
            new ComponentDef("LEGACY", "Legacy Registered Documents Digitization", List.of(
                    ind("Total pages", "legacy_total_pages"),
                    ind("Pages digitised", "legacy_total_digitised_pages"))),
            new ComponentDef("LEGACY_REVENUE", "Legacy Revenue Records Digitization", List.of(
                    ind("Total pages", "revenue_legacy_total_pages"),
                    ind("Pages digitised",
                            "COALESCE(revenue_legacy_digitised_state_funds_pages, 0) + COALESCE(revenue_legacy_digitised_dilrmp_funds_pages, 0)",
                            "COALESCE(revenue_legacy_digitised_state_funds_pages, 0) + COALESCE(revenue_legacy_digitised_dilrmp_funds_pages, 0)",
                            false)))
    );

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private StateRepositry stateRepositry;

    @Autowired
    private DistrictRepositry districtRepositry;

    public List<ComponentDef> components() {
        return COMPONENTS;
    }

    public LocalDate firstAvailableDate() {
        Object min = entityManager.createNativeQuery("SELECT MIN(backup_date) FROM districtmisdata_entry_backup")
                .getSingleResult();
        if (min instanceof java.sql.Date) {
            return ((java.sql.Date) min).toLocalDate();
        }
        if (min instanceof LocalDate) {
            return (LocalDate) min;
        }
        return null;
    }

    public List<State> states() {
        return stateRepositry.findAllOrderByStateName();
    }

    public List<District> districts(Long stateId) {
        return stateId == null ? Collections.emptyList() : districtRepositry.findAllDistrictByStateID(stateId);
    }

    public Report build(LocalDate fromDate, LocalDate toDate, String component, Long stateId, Long districtId) {
        LocalDate today = LocalDate.now();
        LocalDate minDate = firstAvailableDate();
        if (toDate == null || toDate.isAfter(today)) {
            toDate = today;
        }
        if (fromDate == null) {
            fromDate = toDate.minusMonths(1);
        }
        if (fromDate.isAfter(toDate)) {
            LocalDate swap = fromDate;
            fromDate = toDate;
            toDate = swap;
        }
        if (minDate != null && fromDate.isBefore(minDate)) {
            fromDate = minDate;
        }
        if (minDate != null && toDate.isBefore(minDate)) {
            toDate = minDate;
        }

        List<ComponentDef> selected = COMPONENTS.stream()
                .filter(c -> component == null || ALL.equals(component) || c.key.equals(component))
                .collect(Collectors.toList());
        if (selected.isEmpty()) {
            selected = COMPONENTS;
        }

        Map<Long, double[]> fromValues = districtValues(fromDate, today);
        Map<Long, double[]> toValues = districtValues(toDate, today);

        Report report = new Report();
        report.fromDate = fromDate;
        report.toDate = toDate;
        report.fromLabel = fromDate.format(DISPLAY);
        report.toLabel = toDate.format(DISPLAY);
        report.minDate = minDate;
        report.maxDate = today;
        report.component = selected.size() == 1 ? selected.get(0).key : ALL;
        report.toIsLive = !toDate.isBefore(today);

        List<Unit> units = new ArrayList<>();
        if (stateId == null) {
            report.level = Level.STATES;
            Map<Long, List<Long>> districtsByState = new HashMap<>();
            for (District d : districtRepositry.findAll()) {
                if (d.getState() != null) {
                    districtsByState.computeIfAbsent(d.getState().getId(), k -> new ArrayList<>()).add(d.getId());
                }
            }
            for (State s : stateRepositry.findAllOrderByStateName()) {
                units.add(new Unit(s.getId(), s.getName(), districtsByState.getOrDefault(s.getId(), Collections.emptyList())));
            }
        } else {
            State state = stateRepositry.findById(stateId).orElse(null);
            report.stateId = stateId;
            report.stateName = state != null ? state.getName() : "";
            List<District> districts = districtRepositry.findAllDistrictByStateID(stateId);
            if (districtId != null) {
                districts = districts.stream().filter(d -> d.getId().equals(districtId)).collect(Collectors.toList());
            }
            if (districtId != null && !districts.isEmpty()) {
                report.level = Level.DISTRICT;
                report.districtId = districtId;
                report.districtName = districts.get(0).getName();
            } else {
                report.level = Level.DISTRICTS;
            }
            districts.sort(Comparator.comparing(District::getName, String.CASE_INSENSITIVE_ORDER));
            for (District d : districts) {
                units.add(new Unit(d.getId(), d.getName(), List.of(d.getId())));
            }
        }

        int offset = 0;
        Map<String, Integer> offsets = new LinkedHashMap<>();
        for (ComponentDef def : COMPONENTS) {
            offsets.put(def.key, offset);
            offset += def.indicators.size();
        }

        List<ComponentTable> tables = new ArrayList<>();
        for (ComponentDef def : selected) {
            int start = offsets.get(def.key);
            int size = def.indicators.size();
            ComponentTable table = new ComponentTable();
            table.key = def.key;
            table.title = def.title;
            table.indicators = def.indicators;
            double[] totalFrom = new double[size];
            double[] totalTo = new double[size];
            int sno = 1;
            int totalMissing = 0;
            for (Unit unit : units) {
                double[] from = sum(fromValues, unit.districtIds, start, size);
                double[] to = sum(toValues, unit.districtIds, start, size);
                for (int i = 0; i < size; i++) {
                    totalFrom[i] += from[i];
                    totalTo[i] += to[i];
                }
                Row row = row(String.valueOf(sno++), unit.id, unit.name, def.indicators, from, to);
                row.missingFrom = missingFrom(fromValues, toValues, unit.districtIds);
                totalMissing += row.missingFrom;
                table.rows.add(row);
            }
            String totalName = report.level == Level.STATES ? "Grand Total" : "Total (" + report.stateName + ")";
            table.total = row("", null, totalName, def.indicators, totalFrom, totalTo);
            table.total.missingFrom = totalMissing;
            report.missingFromDistricts = totalMissing;
            tables.add(table);
        }
        report.tables = tables;
        report.title = "Physical Progress between " + report.fromLabel + " and " + report.toLabel;
        switch (report.level) {
            case STATES:
                report.scope = "All States / UTs";
                break;
            case DISTRICTS:
                report.scope = "State / UT: " + report.stateName + " (District-wise)";
                break;
            default:
                report.scope = "District: " + report.districtName + ", State / UT: " + report.stateName;
                break;
        }
        report.note = "Figures are from the District MIS data entered by States/UTs. "
                + "Value as on a date is the latest data saved on or before that date"
                + (report.toIsLive ? "; figures as on today are live." : ".")
                + " Progress = value as on " + report.toLabel + " minus value as on " + report.fromLabel + ".";
        if (report.missingFromDistricts > 0) {
            report.missingNote = "* " + report.missingFromDistricts + " district(s) had no data saved as on "
                    + report.fromLabel + ", so their full value as on " + report.toLabel + " is counted as progress.";
        }
        return report;
    }

    /** Districts with data as on the end date but none saved as on the start date. */
    private static int missingFrom(Map<Long, double[]> fromValues, Map<Long, double[]> toValues, List<Long> districtIds) {
        int missing = 0;
        for (Long id : districtIds) {
            if (!fromValues.containsKey(id) && toValues.containsKey(id)) {
                missing++;
            }
        }
        return missing;
    }

    private Map<Long, double[]> districtValues(LocalDate asOnDate, LocalDate today) {
        List<Indicator> all = COMPONENTS.stream().flatMap(c -> c.indicators.stream()).collect(Collectors.toList());
        String liveCols = all.stream().map(i -> numeric(i.liveExpr)).collect(Collectors.joining(", "));
        List<?> rows;
        if (!asOnDate.isBefore(today)) {
            rows = entityManager.createNativeQuery(
                    "SELECT district_id, " + liveCols + " FROM district_mis_data_entry").getResultList();
        } else {
            String backupCols = all.stream().map(i -> numeric(i.backupExpr)).collect(Collectors.joining(", "));
            String sql = "WITH hist AS (SELECT DISTINCT ON (district_id) district_id, " + backupCols
                    + " FROM districtmisdata_entry_backup WHERE backup_date <= :asOnDate"
                    + " ORDER BY district_id, backup_date DESC, id DESC) "
                    + "SELECT * FROM hist UNION ALL "
                    + "SELECT district_id, " + liveCols + " FROM district_mis_data_entry"
                    + " WHERE CAST(last_update_on_date AS date) <= :asOnDate"
                    + " AND district_id NOT IN (SELECT district_id FROM hist)";
            rows = entityManager.createNativeQuery(sql).setParameter("asOnDate", asOnDate).getResultList();
        }
        Map<Long, double[]> values = new HashMap<>();
        for (Object r : rows) {
            Object[] cols = (Object[]) r;
            double[] v = new double[all.size()];
            for (int i = 0; i < v.length; i++) {
                Object c = cols[i + 1];
                v[i] = c instanceof Number ? ((Number) c).doubleValue() : 0d;
            }
            values.put(((Number) cols[0]).longValue(), v);
        }
        return values;
    }

    private static String numeric(String expr) {
        return "CAST(COALESCE(" + expr + ", 0) AS double precision)";
    }

    private static double[] sum(Map<Long, double[]> values, List<Long> districtIds, int start, int size) {
        double[] out = new double[size];
        for (Long id : districtIds) {
            double[] v = values.get(id);
            if (v != null) {
                for (int i = 0; i < size; i++) {
                    out[i] += v[start + i];
                }
            }
        }
        return out;
    }

    private static Row row(String sno, Long id, String name, List<Indicator> indicators, double[] from, double[] to) {
        Row row = new Row();
        row.sno = sno;
        row.id = id;
        row.name = name;
        for (int i = 0; i < indicators.size(); i++) {
            boolean decimal = indicators.get(i).decimal;
            double diff = round(to[i] - from[i], decimal);
            Cell cell = new Cell();
            cell.from = format(from[i], decimal);
            cell.to = format(to[i], decimal);
            cell.progress = (diff > 0 ? "+" : "") + format(diff, decimal);
            cell.sign = diff > 0 ? 1 : (diff < 0 ? -1 : 0);
            row.cells.add(cell);
        }
        return row;
    }

    private static double round(double value, boolean decimal) {
        return BigDecimal.valueOf(value).setScale(decimal ? 2 : 0, RoundingMode.HALF_UP).doubleValue();
    }

    static String format(double value, boolean decimal) {
        BigDecimal v = BigDecimal.valueOf(value).setScale(decimal ? 2 : 0, RoundingMode.HALF_UP);
        boolean negative = v.signum() < 0;
        String plain = v.abs().toPlainString();
        String intPart = plain;
        String fraction = "";
        int dot = plain.indexOf('.');
        if (dot >= 0) {
            intPart = plain.substring(0, dot);
            fraction = plain.substring(dot);
        }
        StringBuilder grouped = new StringBuilder();
        int len = intPart.length();
        for (int i = 0; i < len; i++) {
            grouped.append(intPart.charAt(i));
            int remaining = len - i - 1;
            if (remaining > 0 && (remaining == 3 || (remaining > 3 && (remaining - 3) % 2 == 0))) {
                grouped.append(',');
            }
        }
        return (negative ? "-" : "") + grouped + fraction;
    }

    private static Indicator ind(String label, String column) {
        return new Indicator(label, column, column, false);
    }

    private static Indicator ind(String label, String liveExpr, String backupExpr, boolean decimal) {
        return new Indicator(label, liveExpr, backupExpr, decimal);
    }

    public enum Level { STATES, DISTRICTS, DISTRICT }

    private static final class Unit {
        private final Long id;
        private final String name;
        private final List<Long> districtIds;

        private Unit(Long id, String name, List<Long> districtIds) {
            this.id = id;
            this.name = name;
            this.districtIds = districtIds;
        }
    }

    public static final class ComponentDef {
        public final String key;
        public final String title;
        public final List<Indicator> indicators;

        ComponentDef(String key, String title, List<Indicator> indicators) {
            this.key = key;
            this.title = title;
            this.indicators = indicators;
        }

        public String getKey() {
            return key;
        }

        public String getTitle() {
            return title;
        }
    }

    public static final class Indicator {
        public final String label;
        final String liveExpr;
        final String backupExpr;
        public final boolean decimal;

        Indicator(String label, String liveExpr, String backupExpr, boolean decimal) {
            this.label = label;
            this.liveExpr = liveExpr;
            this.backupExpr = backupExpr;
            this.decimal = decimal;
        }

        public String getLabel() {
            return label;
        }
    }

    public static class Report {
        public Level level;
        public LocalDate fromDate;
        public LocalDate toDate;
        public String fromLabel;
        public String toLabel;
        public LocalDate minDate;
        public LocalDate maxDate;
        public boolean toIsLive;
        public String component;
        public Long stateId;
        public String stateName;
        public Long districtId;
        public String districtName;
        public String title;
        public String scope;
        public String note;
        public int missingFromDistricts;
        public String missingNote;
        public List<ComponentTable> tables;

        public Level getLevel() { return level; }
        public LocalDate getFromDate() { return fromDate; }
        public LocalDate getToDate() { return toDate; }
        public String getFromLabel() { return fromLabel; }
        public String getToLabel() { return toLabel; }
        public LocalDate getMinDate() { return minDate; }
        public LocalDate getMaxDate() { return maxDate; }
        public boolean isToIsLive() { return toIsLive; }
        public String getComponent() { return component; }
        public Long getStateId() { return stateId; }
        public String getStateName() { return stateName; }
        public Long getDistrictId() { return districtId; }
        public String getDistrictName() { return districtName; }
        public String getTitle() { return title; }
        public String getScope() { return scope; }
        public String getNote() { return note; }
        public int getMissingFromDistricts() { return missingFromDistricts; }
        public String getMissingNote() { return missingNote; }
        public List<ComponentTable> getTables() { return tables; }
    }

    public static class ComponentTable {
        public String key;
        public String title;
        public List<Indicator> indicators;
        public List<Row> rows = new ArrayList<>();
        public Row total;

        public String getKey() { return key; }
        public String getTitle() { return title; }
        public List<Indicator> getIndicators() { return indicators; }
        public List<Row> getRows() { return rows; }
        public Row getTotal() { return total; }
    }

    public static class Row {
        public String sno;
        public Long id;
        public String name;
        public List<Cell> cells = new ArrayList<>();
        public int missingFrom;

        public String getSno() { return sno; }
        public Long getId() { return id; }
        public String getName() { return name; }
        public List<Cell> getCells() { return cells; }
        public int getMissingFrom() { return missingFrom; }

        public String getDisplayName() {
            return missingFrom > 0 ? name + " *" : name;
        }
    }

    public static class Cell {
        public String from;
        public String to;
        public String progress;
        /** 1 = increase, 0 = no change, -1 = decrease. */
        public int sign;

        public String getFrom() { return from; }
        public String getTo() { return to; }
        public String getProgress() { return progress; }
        public int getSign() { return sign; }
    }
}
