import java.sql.*;

public class TmpLgdCheck {
    public static void main(String[] args) throws Exception {
        String url = "jdbc:postgresql://localhost:5433/dilrmp4-27-11-26";
        try (Connection c = DriverManager.getConnection(url, "postgres", "postgres")) {
            q(c, "SELECT table_name, column_name, data_type, udt_name, character_maximum_length, numeric_precision "
                    + "FROM information_schema.columns WHERE column_name ILIKE '%lgd%' ORDER BY table_name, column_name");
            q(c, "SELECT id, name, lgd_code FROM district WHERE lgd_code = 325435435");
            q(c, "SELECT id, name, lgd_code FROM district WHERE lgd_code::text LIKE '%325435435%'");
            q(c, "SELECT conname, contype, pg_get_constraintdef(oid) FROM pg_constraint WHERE conrelid = 'public.district'::regclass");
            q(c, "SELECT indexname, indexdef FROM pg_indexes WHERE tablename = 'district'");
            q(c, "SELECT tgname, pg_get_triggerdef(oid) FROM pg_trigger WHERE tgrelid = 'public.district'::regclass AND NOT tgisinternal");
            q(c, "SELECT COUNT(*) AS districts, COUNT(DISTINCT lgd_code) AS distinct_lgd, COUNT(*) FILTER (WHERE lgd_code IS NULL) AS null_lgd FROM district");
            q(c, "SELECT lgd_code, COUNT(*) FROM district GROUP BY lgd_code HAVING COUNT(*) > 1 LIMIT 20");
        }
    }

    static void q(Connection c, String sql) throws SQLException {
        System.out.println("\n--- " + sql);
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            ResultSetMetaData md = rs.getMetaData();
            int n = md.getColumnCount();
            int rows = 0;
            while (rs.next()) {
                rows++;
                StringBuilder line = new StringBuilder();
                for (int i = 1; i <= n; i++) {
                    if (i > 1) line.append(" | ");
                    line.append(md.getColumnLabel(i)).append('=').append(rs.getString(i));
                }
                System.out.println(line);
            }
            if (rows == 0) System.out.println("(no rows)");
        } catch (SQLException ex) {
            System.out.println("ERROR: " + ex.getMessage());
        }
    }
}
