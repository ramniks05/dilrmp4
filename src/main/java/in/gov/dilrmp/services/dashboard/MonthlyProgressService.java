package in.gov.dilrmp.services.dashboard;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Month-wise cumulative progress for a financial year (April to March),
 * taken from the latest PostgreSQL backup in each month.
 */
@Service
public class MonthlyProgressService {

    private static final Logger log = LoggerFactory.getLogger(MonthlyProgressService.class);
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z_][a-z0-9_]*");

    private final JdbcTemplate jdbc;
    private final Map<String, Set<String>> columnCache = new ConcurrentHashMap<>();

    public MonthlyProgressService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> forState(Long stateId, String stateName, Long districtId, String districtName, int startYear) {
        return build(stateId, stateName, districtId, districtName, startYear, districtId == null);
    }

    public Map<String, Object> forDistrict(Long stateId, String stateName, Long districtId, String districtName, int startYear) {
        return build(stateId, stateName, districtId, districtName, startYear, false);
    }

    private Map<String, Object> build(Long stateId, String stateName, Long districtId, String districtName,
                                      int startYear, boolean stateWide) {
        LocalDate fyStart = LocalDate.of(startYear, Month.APRIL, 1);
        LocalDate fyEnd = fyStart.plusYears(1).minusDays(1);
        LocalDate today = LocalDate.now();
        LocalDate queryEnd = fyEnd.isAfter(today) ? today : fyEnd;
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            LocalDate month = fyStart.plusMonths(i);
            labels.add(month.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + month.getYear());
        }
        Integer lgd = stateWide ? lgdCode(stateId) : null;
        List<Map<String, Object>> components = new ArrayList<>();
        if (stateWide) {
            addView(components, "clr", "CLR Completed", "state_clr_report_view_backup", "state_id", stateId,
                    new String[]{"villages_clr_completed"}, new String[]{"clr_completion_percent"}, fyStart, queryEnd, labels);
            addView(components, "ror", "RoR Computerized", "state_clr_report_view_backup", "state_id", stateId,
                    new String[]{"ror_computerized"}, new String[]{"ror_computerized_percent"}, fyStart, queryEnd, labels);
            addView(components, "maps", "Digitized Mapsheets/FMBs/Tippans", "map_digitization_report_view_backup", "lgd_code", lgd,
                    new String[]{"total_digitized_maps_fmb_tippans"}, new String[]{"digitized_maps_fmb_tippans_percent"}, fyStart, queryEnd, labels);
            addView(components, "mrr", "MRR Completed (Out of Sanctioned)", "mrr_report_view_backup", "state_id", stateId,
                    new String[]{"mrr_completed"}, new String[]{"mrr_completed_out_of_sanctioned_percent"}, fyStart, queryEnd, labels);
            addView(components, "survey", "Survey/Resurvey Completed", "survey_resurvey_report_view_backup", "state_id", stateId,
                    new String[]{"villages_drone_flying_completed"}, new String[]{"survey_completed_village_percent"}, fyStart, queryEnd, labels);
            addView(components, "courts", "Computerized/Online Revenue Courts", "rcms_report_view_backup", "state_id", stateId,
                    new String[]{"revenue_courts_computerized"}, new String[]{"revenue_courts_computerized_percent"}, fyStart, queryEnd, labels);
            addView(components, "aadhaar", "Aadhaar Linked With RoR", "linked_aadhaar_report_view_backup", "state_id", stateId,
                    new String[]{"villages_with100percent_ror_linked_aadhaar", "villages_with_100_percent_ror_linked_aadhaar"},
                    new String[]{"villages_with100percent_ror_linked_aadhaar_percent", "villages_with_100_percent_ror_linked_aadhaar_percent"},
                    fyStart, queryEnd, labels);
            addView(components, "sro", "SROs Computerized", "state_registration_report_view_backup", "state_id", stateId,
                    new String[]{"number_of_sros_using_online_registration"},
                    new String[]{"online_registration_percent"}, fyStart, queryEnd, labels);
            addView(components, "ulpinVillages", "ULPIN assigned (No. of Villages)", "map_digitization_report_view_backup", "lgd_code", lgd,
                    new String[]{"villages_with_ulipn", "villages_withulipn"},
                    new String[]{"villages_with_ulipn_percent", "villages_withulipn_percent"}, fyStart, queryEnd, labels);
            addView(components, "ulpinParcels", "ULPIN assigned (No. of Land Parcels)", "map_digitization_report_view_backup", "lgd_code", lgd,
                    new String[]{"land_parcels_with_ulipn"},
                    new String[]{"land_parcels_with_ulipn_percent"}, fyStart, queryEnd, labels);
        } else {
            addDistrictOrMis(components, "clr", "CLR Completed",
                    new String[]{"district_clr_report_view_backup"},
                    new String[]{"villages_clr_completed"}, new String[]{"clr_completion_percent"},
                    new String[]{"villages_computerization_completed"}, new String[]{"total_villages"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "ror", "RoR Computerized",
                    new String[]{"district_clr_report_view_backup"},
                    new String[]{"ror_computerized"}, new String[]{"ror_computerized_percent"},
                    new String[]{"ror_computerized"}, new String[]{"total_ror", "totalror"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "maps", "Digitized Mapsheets/FMBs/Tippans",
                    new String[]{"district_map_digitization_report_view_backup", "district_map_digitization_report_backup"},
                    new String[]{"total_digitized_maps_fmb_tippans"}, new String[]{"digitized_maps_fmb_tippans_percent"},
                    new String[]{"coalesce(digitized_cadastral_maps,0)+coalesce(digitized_fmbs,0)+coalesce(digitized_tippans,0)"},
                    new String[]{"coalesce(total_cadastral_maps,0)+coalesce(total_fmbs,0)+coalesce(total_tippans,0)"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "mrr", "MRR Completed (Out of Sanctioned)",
                    new String[]{"district_mrr_report_view_backup", "district_mrr_view_report_backup"},
                    new String[]{"mrr_completed"}, new String[]{"mrr_completed_out_of_sanctioned_percent"},
                    new String[]{"mrr_completed"}, new String[]{"mrr_sanctioned"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "survey", "Survey/Resurvey Completed",
                    new String[]{"district_survey_resurvey_report_view_backup", "district_survey_resurvey_view_report_backup"},
                    new String[]{"villages_drone_flying_completed"}, new String[]{"survey_completed_village_percent"},
                    new String[]{"villages_drone_flying_completed"}, new String[]{"total_villages"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "courts", "Computerized/Online Revenue Courts",
                    new String[]{"district_rcms_report_view_backup", "district_rcms_report_backup"},
                    new String[]{"revenue_courts_computerized"}, new String[]{"revenue_courts_computerized_percent"},
                    new String[]{"revenue_courts_computerized"}, new String[]{"total_revenue_courts"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "aadhaar", "Aadhaar Linked With RoR",
                    new String[]{"district_linked_aadhaar_report_view_backup", "district_linked_aadhaar_view_report_backup"},
                    new String[]{"villages_with100percent_ror_linked_aadhaar", "villages_with_100_percent_ror_linked_aadhaar"},
                    new String[]{"villages_with100percent_ror_linked_aadhaar_percent", "villages_with_100_percent_ror_linked_aadhaar_percent"},
                    new String[]{"villages_with_100_percent_ror_linked_aadhaar", "villages_with100percent_ror_linked_aadhaar"},
                    new String[]{"total_villages"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "sro", "SROs Computerized",
                    new String[]{},
                    new String[]{}, new String[]{},
                    new String[]{"sro_computerized"}, new String[]{"totalsro", "total_sro"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "ulpinVillages", "ULPIN assigned (No. of Villages)",
                    new String[]{"district_map_digitization_report_view_backup", "district_map_digitization_report_backup"},
                    new String[]{"villages_with_ulipn", "villages_withulipn"},
                    new String[]{"villages_with_ulipn_percent", "villages_withulipn_percent"},
                    new String[]{"villages_with_ulipn", "villages_withulipn"}, new String[]{"total_villages"},
                    stateId, districtId, fyStart, queryEnd, labels);
            addDistrictOrMis(components, "ulpinParcels", "ULPIN assigned (No. of Land Parcels)",
                    new String[]{"district_map_digitization_report_view_backup", "district_map_digitization_report_backup"},
                    new String[]{"land_parcels_with_ulipn"}, new String[]{"land_parcels_with_ulipn_percent"},
                    new String[]{"land_parcels_with_ulipn"}, new String[]{"total_land_parcels"},
                    stateId, districtId, fyStart, queryEnd, labels);
        }
        addMis(components, "legacyRegistered", "Legacy Registered Documents Digitized (New)",
                new String[]{"legacy_total_digitised_pages"}, new String[]{"legacy_total_pages"},
                stateId, districtId, fyStart, queryEnd, labels);
        addMis(components, "legacyRevenue", "Legacy Revenue Record Digitized (New)",
                new String[]{"coalesce(revenue_legacy_digitised_state_funds_pages,0)+coalesce(revenue_legacy_digitised_dilrmp_funds_pages,0)"},
                new String[]{"revenue_legacy_total_pages"},
                stateId, districtId, fyStart, queryEnd, labels);
        addMis(components, "sroModern", "SROs Modernized on lines of Passport Seva Kendra (New)",
                new String[]{"coalesce(sros_modernised_state_funds,0)+coalesce(sros_modernised_dilrmp_funds,0)"},
                new String[]{"sro_computerized"},
                stateId, districtId, fyStart, queryEnd, labels);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("financialYear", startYear + "-" + String.format("%02d", (startYear + 1) % 100));
        out.put("stateName", stateName == null ? "" : stateName);
        out.put("districtName", districtName == null || districtName.isBlank() ? "All Districts" : districtName);
        out.put("months", labels);
        out.put("components", components);
        return out;
    }

    private void addView(List<Map<String, Object>> components, String key, String label, String table, String keyColumn,
                         Object keyValue, String[] achievementNames, String[] percentNames,
                         LocalDate from, LocalDate to, List<String> labels) {
        if (keyValue == null) {
            components.add(empty(key, label, labels));
            return;
        }
        String achievement = firstColumn(table, achievementNames);
        String percent = firstColumn(table, percentNames);
        if (percent == null && achievement == null) {
            components.add(empty(key, label, labels));
            return;
        }
        String sql = "select to_char(mon, 'YYYY-MM') mon, achievement, percent from ("
                + " select distinct on (date_trunc('month', backup_date)) date_trunc('month', backup_date) mon, "
                + (achievement == null ? "null" : achievement) + " achievement, "
                + (percent == null ? "null" : percent) + " percent from " + table
                + " where " + keyColumn + " = ? and backup_date >= ? and backup_date <= ? "
                + " order by date_trunc('month', backup_date), backup_date desc, id desc) s order by mon";
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(sql, keyValue, Date.valueOf(from), Date.valueOf(to));
            components.add(fromRows(key, label, labels, from, rows, false));
        } catch (RuntimeException ex) {
            log.warn("Monthly progress view {} failed: {}", label, ex.getMessage());
            components.add(empty(key, label, labels));
        }
    }

    private void addDistrictOrMis(List<Map<String, Object>> components, String key, String label, String[] tables,
                                  String[] achievementNames, String[] percentNames, String[] numerators, String[] denominators,
                                  Long stateId, Long districtId, LocalDate from, LocalDate to, List<String> labels) {
        for (String table : tables) {
            String achievement = firstColumn(table, achievementNames);
            String percent = firstColumn(table, percentNames);
            if (percent == null && achievement == null) {
                continue;
            }
            addView(components, key, label, table, "district_id", districtId, achievementNames, percentNames, from, to, labels);
            return;
        }
        addMis(components, key, label, numerators, denominators, stateId, districtId, from, to, labels);
    }

    private void addMis(List<Map<String, Object>> components, String key, String label, String[] numerators, String[] denominators,
                        Long stateId, Long districtId, LocalDate from, LocalDate to, List<String> labels) {
        Set<String> cols = columns("districtmisdata_entry_backup");
        String numerator = firstReady(cols, numerators);
        String denominator = firstReady(cols, denominators);
        if (numerator == null || denominator == null || stateId == null) {
            components.add(empty(key, label, labels));
            return;
        }
        String districtSql = districtId == null ? "" : " and district_id = ? ";
        String sql = "select to_char(m.month_start, 'YYYY-MM') mon, coalesce(sum(num), 0) achievement, coalesce(sum(den), 0) base "
                + "from generate_series(CAST(? AS date), CAST(? AS date), interval '1 month') m(month_start) "
                + "join lateral (select distinct on (district_id) " + numerator + " num, " + denominator + " den "
                + "from districtmisdata_entry_backup where state_id = ? " + districtSql
                + " and backup_date <= (m.month_start + interval '1 month' - interval '1 day')::date "
                + "order by district_id, backup_date desc, id desc) s on true "
                + "group by m.month_start order by m.month_start";
        try {
            List<Map<String, Object>> rows = districtId == null
                    ? jdbc.queryForList(sql, Date.valueOf(from.withDayOfMonth(1)), Date.valueOf(to.withDayOfMonth(1)), stateId)
                    : jdbc.queryForList(sql, Date.valueOf(from.withDayOfMonth(1)), Date.valueOf(to.withDayOfMonth(1)), stateId, districtId);
            components.add(fromRows(key, label, labels, from, rows, true));
        } catch (RuntimeException ex) {
            log.warn("Monthly progress MIS {} failed: {}", label, ex.getMessage());
            components.add(empty(key, label, labels));
        }
    }

    private Map<String, Object> fromRows(String key, String label, List<String> labels, LocalDate fyStart,
                                         List<Map<String, Object>> rows, boolean ratio) {
        Map<String, Map<String, Object>> byMonth = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            byMonth.put(String.valueOf(row.get("mon")), row);
        }
        List<Object> achievement = new ArrayList<>();
        List<Object> percentage = new ArrayList<>();
        LocalDate todayMonth = LocalDate.now().withDayOfMonth(1);
        for (int i = 0; i < labels.size(); i++) {
            LocalDate month = fyStart.plusMonths(i);
            if (month.isAfter(todayMonth)) {
                achievement.add(null);
                percentage.add(null);
                continue;
            }
            String monthKey = month.getYear() + "-" + String.format("%02d", month.getMonthValue());
            Map<String, Object> row = byMonth.get(monthKey);
            if (row == null) {
                achievement.add(null);
                percentage.add(null);
                continue;
            }
            double achieved = toDouble(row.get("achievement"));
            achievement.add(Math.round(achieved));
            if (ratio) {
                double base = toDouble(row.get("base"));
                percentage.add(base <= 0 ? 0 : round2(achieved * 100.0 / base));
            } else {
                percentage.add(round2(toDouble(row.get("percent"))));
            }
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("label", label);
        item.put("achievement", achievement);
        item.put("percentage", percentage);
        return item;
    }

    private Map<String, Object> empty(String key, String label, List<String> labels) {
        List<Object> blanks = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            blanks.add(null);
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("label", label);
        item.put("achievement", blanks);
        item.put("percentage", new ArrayList<>(blanks));
        return item;
    }

    private Integer lgdCode(Long stateId) {
        try {
            return jdbc.queryForObject("select lgd_code from state where id = ?", Integer.class, stateId);
        } catch (RuntimeException ex) {
            log.warn("Could not read LGD code for state {}: {}", stateId, ex.getMessage());
            return null;
        }
    }

    private String firstColumn(String table, String[] names) {
        Set<String> cols = columns(table);
        for (String name : names) {
            if (cols.contains(name)) {
                return name;
            }
        }
        return null;
    }

    private String firstReady(Set<String> cols, String[] expressions) {
        for (String expression : expressions) {
            if (expressionReady(cols, expression)) {
                return expression;
            }
        }
        return null;
    }

    private Set<String> columns(String table) {
        return columnCache.computeIfAbsent(table, name -> {
            try {
                return Set.copyOf(jdbc.queryForList(
                        "select column_name from information_schema.columns where table_schema = current_schema() and table_name = ?",
                        String.class, name));
            } catch (RuntimeException ex) {
                log.warn("Could not read columns for {}: {}", name, ex.getMessage());
                return Set.of();
            }
        });
    }

    private boolean expressionReady(Set<String> columns, String expression) {
        Matcher matcher = IDENTIFIER.matcher(expression);
        boolean saw = false;
        while (matcher.find()) {
            saw = true;
            String token = matcher.group();
            if ("coalesce".equals(token)) {
                continue;
            }
            if (!columns.contains(token)) {
                return false;
            }
        }
        return saw;
    }

    private static double toDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
