package in.gov.dilrmp.configs;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;

/**
 * Adds the Map Digitization Question [18 (a)] village count column when it is missing.
 */
@Component
@Order(40)
public class MapDigitizationQuestion18aSchemaUpdater implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(MapDigitizationQuestion18aSchemaUpdater.class);

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            addColumn("district_mis_data_entry");
            addColumn("districtmisdata_entry_backup");
            addColumn("map_digitization_report_view_backup");
            addColumn("district_map_digitization_report_backup");
            updateReportViews();
            logger.info("Map Digitization Question [18 (a)] village count column is ready.");
        } catch (Exception ex) {
            logger.warn("Could not update Map Digitization Question [18 (a)] schema: {}", ex.getMessage());
        }
    }

    private void updateReportViews() throws Exception {
        if (viewUsesAsOnDateCount("map_digitization_report_view")
                && viewUsesAsOnDateCount("district_map_digitization_report_view")) {
            return;
        }
        String sql = StreamUtils.copyToString(
                new ClassPathResource("sql/map-digitization-question-19-views.sql").getInputStream(),
                StandardCharsets.UTF_8);
        for (String statement : sql.split(";")) {
            String trimmed = statement.trim();
            if (!trimmed.isEmpty()) {
                entityManager.createNativeQuery(trimmed).executeUpdate();
            }
        }
    }

    private boolean viewUsesAsOnDateCount(String viewName) {
        Object definition = entityManager.createNativeQuery(
                        "SELECT pg_get_viewdef('public." + viewName + "'::regclass, true)")
                .getSingleResult();
        return definition != null && definition.toString().contains("villages_updated_current_ownership_as_on_date");
    }

    private void addColumn(String tableName) {
        if (!tableExists(tableName) || columnExists(tableName, "villages_updated_current_ownership_as_on_date")) {
            return;
        }
        entityManager.createNativeQuery(
                "ALTER TABLE " + tableName
                        + " ADD COLUMN villages_updated_current_ownership_as_on_date integer DEFAULT 0")
                .executeUpdate();
        entityManager.createNativeQuery(
                "UPDATE " + tableName
                        + " SET villages_updated_current_ownership_as_on_date = 0"
                        + " WHERE villages_updated_current_ownership_as_on_date IS NULL")
                .executeUpdate();
    }

    private boolean tableExists(String tableName) {
        Number count = (Number) entityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM information_schema.tables "
                                + "WHERE table_schema = 'public' AND table_name = :tableName")
                .setParameter("tableName", tableName)
                .getSingleResult();
        return count != null && count.intValue() > 0;
    }

    private boolean columnExists(String tableName, String columnName) {
        Number count = (Number) entityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM information_schema.columns "
                                + "WHERE table_schema = 'public' AND table_name = :tableName AND column_name = :columnName")
                .setParameter("tableName", tableName)
                .setParameter("columnName", columnName)
                .getSingleResult();
        return count != null && count.intValue() > 0;
    }
}
