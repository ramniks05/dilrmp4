package in.gov.dilrmp.services.physicalProgressServices;

import in.gov.dilrmp.services.physicalProgressServices.StateReportsAsOnDateService.Component;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * History of one physical progress report cell: when its current value was first seen and the values before it.
 * State and all-India cells come from the nightly state report backups, district cells from the nightly district
 * report backups; fields that are only in district data entry come from the data-entry history
 * (summed over districts for State and all-India cells).
 */
@Service
public class CellHistoryService {

    public static final long NATIONAL_ID = 999L;
    private static final int MAX_RUNS = 6;
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final String ENTRY_HISTORY = "districtmisdata_entry_backup";
    private static final String ENTRY_CURRENT = "district_mis_data_entry";

    public enum Level { N, S, D }

    /** Snapshot table and the column that identifies the row. */
    private static final class Source {
        final String table;
        final String keyColumn;

        Source(String table, String keyColumn) {
            this.table = table;
            this.keyColumn = keyColumn;
        }
    }

    private static final Map<Component, Source> STATE_SOURCES = new EnumMap<>(Component.class);
    private static final Map<Component, Source> DISTRICT_SOURCES = new EnumMap<>(Component.class);
    /** Report fields whose stored column has another name, or that are the sum of several columns. */
    private static final Map<Component, Map<String, String[]>> ALIASES = new EnumMap<>(Component.class);

    static {
        STATE_SOURCES.put(Component.CLR, new Source("state_clr_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.AADHAAR, new Source("linked_aadhaar_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.MAP, new Source("map_digitization_report_view_backup", "lgd_code"));
        STATE_SOURCES.put(Component.MRR, new Source("mrr_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.SURVEY, new Source("survey_resurvey_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.RCMS, new Source("rcms_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.SRO, new Source("state_registration_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.LEGACY, new Source("mrr_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.SRO_MODERNIZATION, new Source("state_registration_report_view_backup", "state_id"));
        STATE_SOURCES.put(Component.LEGACY_REVENUE, new Source("mrr_report_view_backup", "state_id"));

        DISTRICT_SOURCES.put(Component.CLR, new Source("district_clr_report_view_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.AADHAAR, new Source("district_linked_aadhaar_view_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.MAP, new Source("district_map_digitization_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.MRR, new Source("district_mrr_view_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.SURVEY, new Source("district_survey_resurvey_view_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.RCMS, new Source("district_rcms_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.LEGACY, new Source("district_mrr_view_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.SRO_MODERNIZATION, new Source("district_mrr_view_report_backup", "district_id"));
        DISTRICT_SOURCES.put(Component.LEGACY_REVENUE, new Source("district_mrr_view_report_backup", "district_id"));

        Map<String, String[]> aadhaar = new HashMap<>();
        aadhaar.put("landownerslinkedwithaadhaar", new String[]{"landownersaadhar"});
        ALIASES.put(Component.AADHAAR, aadhaar);

        Map<String, String[]> sroModernization = new HashMap<>();
        sroModernization.put("totalsros", new String[]{"totalsro"});
        sroModernization.put("srosmodernisedtotal", new String[]{"srosmodernisedstatefunds", "srosmoderniseddilrmpfunds"});
        sroModernization.put("srosusingonlineregistration", new String[]{"numberofsrosusingonlineregistration"});
        ALIASES.put(Component.SRO_MODERNIZATION, sroModernization);

        Map<String, String[]> legacyRevenue = new HashMap<>();
        legacyRevenue.put("totalpages", new String[]{"revenuelegacytotalpages"});
        legacyRevenue.put("digitisedstatefundspages", new String[]{"revenuelegacydigitisedstatefundspages"});
        legacyRevenue.put("digitiseddilrmpfundspages", new String[]{"revenuelegacydigitiseddilrmpfundspages"});
        legacyRevenue.put("totaldigitisedpages", new String[]{"revenuelegacydigitisedstatefundspages", "revenuelegacydigitiseddilrmpfundspages"});
        legacyRevenue.put("digitiseduptoyear", new String[]{"revenuelegacydigitiseduptoyear"});
        ALIASES.put(Component.LEGACY_REVENUE, legacyRevenue);
    }

    /** One stretch of days with the same value; newest first in {@link Result#getRuns()}. */
    public static final class Run {
        private final String value;
        private final String from;
        private final String to;
        private final String note;

        Run(String value, String from, String to, String note) {
            this.value = value;
            this.from = from;
            this.to = to;
            this.note = note;
        }

        public String getValue() { return value; }
        public String getFrom() { return from; }
        public String getTo() { return to; }
        public String getNote() { return note; }
    }

    public static final class Result {
        private final boolean available;
        private final String message;
        private final String source;
        private final String historyFrom;
        private final List<Run> runs;

        Result(boolean available, String message, String source, String historyFrom, List<Run> runs) {
            this.available = available;
            this.message = message;
            this.source = source;
            this.historyFrom = historyFrom;
            this.runs = runs;
        }

        static Result unavailable(String message) {
            return new Result(false, message, null, null, Collections.emptyList());
        }

        public boolean isAvailable() { return available; }
        public String getMessage() { return message; }
        /** Where the values come from, shown under the history. */
        public String getSource() { return source; }
        /** First day with stored data for this cell. */
        public String getHistoryFrom() { return historyFrom; }
        public List<Run> getRuns() { return runs; }
    }

    @PersistenceContext
    private EntityManager entityManager;

    private final Map<String, Map<String, String>> columnCache = new ConcurrentHashMap<>();

    /**
     * @param shownValue value displayed on the page; on live pages a difference from the last nightly snapshot
     *                   means it was updated today
     * @param asOnDate   date of an as-on-date page (history up to that day only), or null for live pages
     */
    public Result getHistory(Component component, Level level, long id, String field, String shownValue, LocalDate asOnDate) {
        String key = normalize(stripFormattingPrefix(field));
        if (key.isEmpty()) {
            return Result.unavailable("No history for this column.");
        }
        String[] wanted = ALIASES.getOrDefault(component, Collections.emptyMap()).getOrDefault(key, new String[]{key});
        boolean live = asOnDate == null || !asOnDate.isBefore(LocalDate.now());
        LocalDate until = live ? null : asOnDate;

        Source source = level == Level.D ? DISTRICT_SOURCES.get(component) : STATE_SOURCES.get(component);
        long rowId = level == Level.N ? NATIONAL_ID : id;
        if (source != null) {
            List<String> columns = resolve(source.table, wanted);
            if (columns != null) {
                TreeMap<LocalDate, Object> series = snapshotSeries(source, columns, rowId, until);
                return build(series, Collections.emptyMap(), live ? shownValue : null,
                        level == Level.D ? "Nightly district report snapshot" : "Nightly State report snapshot");
            }
        }

        if (resolve(ENTRY_HISTORY, wanted) != null) {
            return entryHistory(level, component, id, wanted, until);
        }

        if (level == Level.D) {
            // State-wide Yes/No answers are shown on every district row.
            Source state = STATE_SOURCES.get(component);
            Long stateId = districtStateId(id);
            if (state != null && stateId != null) {
                List<String> columns = resolve(state.table, wanted);
                if (columns != null) {
                    long stateKey = "lgd_code".equals(state.keyColumn) ? stateLgdCode(stateId) : stateId;
                    TreeMap<LocalDate, Object> series = snapshotSeries(state, columns, stateKey, until);
                    return build(series, Collections.emptyMap(), live ? shownValue : null,
                            "State-level value (same for all districts of the State)");
                }
            }
        }
        return Result.unavailable("History is not stored for this column. It is worked out from other columns of the report.");
    }

    private Result entryHistory(Level level, Component component, long id, String[] wanted, LocalDate until) {
        List<String> histColumns = resolve(ENTRY_HISTORY, wanted);
        List<String> currentColumns = resolve(ENTRY_CURRENT, wanted);
        String scope;
        Long scopeId = null;
        if (level == Level.D) {
            scope = "district_id";
            scopeId = id;
        } else if (level == Level.S) {
            scope = "state_id";
            scopeId = component == Component.MAP ? stateIdForLgd(id) : id;
            if (scopeId == null) {
                return Result.unavailable("State not found.");
            }
        } else {
            scope = null;
        }

        // district -> (date -> value): the value saved at the end of that day
        Map<Long, TreeMap<LocalDate, BigDecimal>> byDistrict = new HashMap<>();
        String where = scope == null ? "" : " WHERE " + scope + " = :scopeId";
        List<Object[]> hist = query("SELECT district_id, backup_date, " + sumExpression(histColumns)
                + " FROM " + ENTRY_HISTORY + where + " ORDER BY backup_date, id", scopeId);
        for (Object[] row : hist) {
            add(byDistrict, row);
        }
        if (currentColumns != null) {
            List<Object[]> current = query("SELECT district_id, CAST(last_update_on_date AS date), " + sumExpression(currentColumns)
                    + " FROM " + ENTRY_CURRENT + where + (where.isEmpty() ? " WHERE" : " AND")
                    + " last_update_on_date IS NOT NULL", scopeId);
            for (Object[] row : current) {
                add(byDistrict, row);
            }
        }
        if (until != null) {
            byDistrict.values().forEach(m -> m.tailMap(until, false).clear());
        }

        TreeMap<LocalDate, Object> series = new TreeMap<>();
        Map<LocalDate, String> notes = new HashMap<>();
        if (level == Level.D) {
            series.putAll(byDistrict.getOrDefault(id, new TreeMap<>()));
        } else {
            int districts = byDistrict.size();
            TreeMap<LocalDate, Map<Long, BigDecimal>> changes = new TreeMap<>();
            byDistrict.forEach((districtId, values) -> values.forEach((date, value) ->
                    changes.computeIfAbsent(date, d -> new HashMap<>()).put(districtId, value)));
            Map<Long, BigDecimal> latest = new HashMap<>();
            for (Map.Entry<LocalDate, Map<Long, BigDecimal>> day : changes.entrySet()) {
                latest.putAll(day.getValue());
                BigDecimal sum = latest.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                series.put(day.getKey(), sum);
                if (latest.size() < districts) {
                    notes.put(day.getKey(), "Partial: " + latest.size() + " of " + districts + " districts had saved data by then");
                }
            }
        }
        return build(series, notes, null, level == Level.D
                ? "District data entry history"
                : "Sum of district data entry history");
    }

    private static void add(Map<Long, TreeMap<LocalDate, BigDecimal>> byDistrict, Object[] row) {
        if (row[0] == null || row[1] == null) {
            return;
        }
        LocalDate date = toLocalDate(row[1]);
        BigDecimal value = row[2] == null ? BigDecimal.ZERO : new BigDecimal(row[2].toString());
        byDistrict.computeIfAbsent(((Number) row[0]).longValue(), k -> new TreeMap<>()).put(date, value);
    }

    private TreeMap<LocalDate, Object> snapshotSeries(Source source, List<String> columns, long rowId, LocalDate until) {
        String value = columns.size() == 1 ? columns.get(0) : sumExpression(columns);
        String sql = "SELECT backup_date, " + value + " FROM " + source.table
                + " WHERE " + source.keyColumn + " = :rowId"
                + (until != null ? " AND backup_date <= :until" : "")
                + " ORDER BY backup_date, id";
        jakarta.persistence.Query q = entityManager.createNativeQuery(sql).setParameter("rowId", rowId);
        if (until != null) {
            q.setParameter("until", until);
        }
        TreeMap<LocalDate, Object> series = new TreeMap<>();
        for (Object row : q.getResultList()) {
            Object[] r = (Object[]) row;
            series.put(toLocalDate(r[0]), r[1]);
        }
        return series;
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> query(String sql, Long scopeId) {
        jakarta.persistence.Query q = entityManager.createNativeQuery(sql);
        if (scopeId != null) {
            q.setParameter("scopeId", scopeId);
        }
        return q.getResultList();
    }

    /** Turns a date-ordered series into runs of equal values, newest first. */
    private static Result build(TreeMap<LocalDate, Object> series, Map<LocalDate, String> notes, String shownValue, String source) {
        if (series.isEmpty()) {
            return Result.unavailable("No saved history for this cell yet.");
        }
        List<Run> runs = new ArrayList<>();
        Object runValue = null;
        LocalDate runStart = null;
        LocalDate previousDate = null;
        String runNote = null;
        boolean first = true;
        for (Map.Entry<LocalDate, Object> e : series.entrySet()) {
            if (first || !same(runValue, e.getValue())) {
                if (!first) {
                    runs.add(new Run(display(runValue), runStart.format(DISPLAY), previousDate.format(DISPLAY), runNote));
                }
                runValue = e.getValue();
                runStart = e.getKey();
                runNote = notes.get(e.getKey());
                first = false;
            }
            previousDate = e.getKey();
        }
        String lastShown = display(runValue);
        if (shownValue != null && !shownValue.isBlank() && differs(shownValue, runValue)) {
            runs.add(new Run(display(runValue), runStart.format(DISPLAY), previousDate.format(DISPLAY), runNote));
            runs.add(new Run(shownValue.trim(), LocalDate.now().format(DISPLAY), null,
                    "Changed after the last nightly snapshot (" + previousDate.format(DISPLAY) + ")"));
        } else {
            runs.add(new Run(lastShown, runStart.format(DISPLAY), null, runNote));
        }
        Collections.reverse(runs);
        List<Run> latest = runs.size() > MAX_RUNS ? new ArrayList<>(runs.subList(0, MAX_RUNS)) : runs;
        return new Result(true, null, source, series.firstKey().format(DISPLAY), latest);
    }

    private static boolean same(Object a, Object b) {
        BigDecimal x = toNumber(a);
        BigDecimal y = toNumber(b);
        if (x != null && y != null) {
            return x.compareTo(y) == 0;
        }
        return display(a).equalsIgnoreCase(display(b));
    }

    /** Page values are rounded and may show blanks as 0 or "-", so only clear differences count. */
    private static boolean differs(String shown, Object stored) {
        String text = shown.trim();
        BigDecimal page = toNumber(text.replace(",", ""));
        BigDecimal saved = stored == null ? BigDecimal.ZERO : toNumber(stored);
        if (page != null && saved != null) {
            return page.subtract(saved).abs().compareTo(new BigDecimal("0.01")) > 0;
        }
        if (page != null || saved != null || text.equals("-") || text.isEmpty()) {
            return false;
        }
        return !text.equalsIgnoreCase(display(stored));
    }

    private static BigDecimal toNumber(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String display(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof Boolean) {
            return (Boolean) value ? "Yes" : "No";
        }
        if (value instanceof java.util.Date || value instanceof LocalDate || value instanceof java.time.LocalDateTime) {
            return toLocalDate(value).format(DISPLAY);
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
        }
        return value.toString();
    }

    private static LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate) {
            return (LocalDate) value;
        }
        if (value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate();
        }
        if (value instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) value).toLocalDateTime().toLocalDate();
        }
        if (value instanceof java.time.LocalDateTime) {
            return ((java.time.LocalDateTime) value).toLocalDate();
        }
        if (value instanceof java.util.Date) {
            return new java.sql.Date(((java.util.Date) value).getTime()).toLocalDate();
        }
        return LocalDate.parse(value.toString().substring(0, 10));
    }

    private static String sumExpression(List<String> columns) {
        StringBuilder sql = new StringBuilder();
        for (String column : columns) {
            if (sql.length() > 0) {
                sql.append(" + ");
            }
            sql.append("COALESCE(CAST(").append(column).append(" AS numeric), 0)");
        }
        return sql.toString();
    }

    /** Real column names for the wanted fields, or null if the table lacks any of them. Names never come from the request. */
    private List<String> resolve(String table, String[] wanted) {
        Map<String, String> columns = columns(table);
        List<String> out = new ArrayList<>();
        for (String w : wanted) {
            String column = columns.get(w);
            if (column == null) {
                return null;
            }
            out.add(column);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> columns(String table) {
        return columnCache.computeIfAbsent(table, t -> {
            List<Object> names = entityManager.createNativeQuery(
                            "SELECT column_name FROM information_schema.columns WHERE table_name = :t")
                    .setParameter("t", t)
                    .getResultList();
            Map<String, String> map = new LinkedHashMap<>();
            for (Object name : names) {
                String column = name.toString();
                if (!column.equals("id") && !column.equals("backup_date")) {
                    map.put(normalize(column), column);
                }
            }
            return map;
        });
    }

    private Long districtStateId(long districtId) {
        List<?> rows = entityManager.createNativeQuery("SELECT state_id FROM district WHERE id = :id")
                .setParameter("id", districtId).getResultList();
        return rows.isEmpty() || rows.get(0) == null ? null : ((Number) rows.get(0)).longValue();
    }

    private long stateLgdCode(long stateId) {
        List<?> rows = entityManager.createNativeQuery("SELECT lgd_code FROM state WHERE id = :id")
                .setParameter("id", stateId).getResultList();
        return rows.isEmpty() || rows.get(0) == null ? stateId : ((Number) rows.get(0)).longValue();
    }

    private Long stateIdForLgd(long lgdCode) {
        List<?> rows = entityManager.createNativeQuery("SELECT id FROM state WHERE lgd_code = :lgd")
                .setParameter("lgd", lgdCode).getResultList();
        return rows.isEmpty() || rows.get(0) == null ? null : ((Number) rows.get(0)).longValue();
    }

    private static String stripFormattingPrefix(String field) {
        String f = field == null ? "" : field.trim();
        String lower = f.toLowerCase(Locale.ROOT);
        for (String prefix : new String[]{"formatting", "formatted", "formating", "formate", "fomate"}) {
            if (lower.startsWith(prefix) && f.length() > prefix.length()) {
                return f.substring(prefix.length());
            }
        }
        return f;
    }

    static String normalize(String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }
}
