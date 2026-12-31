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
 * Adds Survey/Re-survey area questions [32(a)], [33(a)] and [34(a)] when they are missing.
 */
@Component
@Order(50)
public class SurveyAreaQuestionSchemaUpdater implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(SurveyAreaQuestionSchemaUpdater.class);

    private static final String[] COLUMNS = {
            "area_map_1_generated",
            "area_draft_map_published",
            "area_final_promulgation_done"
    };

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            addColumns("district_mis_data_entry");
            addColumns("districtmisdata_entry_backup");
            addReportBackupColumns("survey_resurvey_report_view_backup");
            addReportBackupColumns("district_survey_resurvey_view_report_backup");
            updateReportViews();
            logger.info("Survey/Re-survey area questions [32(a)], [33(a)] and [34(a)] are ready.");
        } catch (Exception ex) {
            logger.warn("Could not update Survey/Re-survey area question schema: {}", ex.getMessage());
        }
    }

    private void addColumns(String tableName) {
        if (!tableExists(tableName)) {
            return;
        }
        for (String columnName : COLUMNS) {
            if (columnExists(tableName, columnName)) {
                continue;
            }
            entityManager.createNativeQuery(
                    "ALTER TABLE " + tableName
                            + " ADD COLUMN " + columnName + " double precision DEFAULT 0")
                    .executeUpdate();
            entityManager.createNativeQuery(
                    "UPDATE " + tableName
                            + " SET " + columnName + " = 0"
                            + " WHERE " + columnName + " IS NULL")
                    .executeUpdate();
        }
    }

    private void addReportBackupColumns(String tableName) {
        if (!tableExists(tableName)) {
            return;
        }
        String[] reportColumns = {
                "area_map1_generated",
                "area_draft_map_published",
                "area_final_promulgation_done"
        };
        for (String columnName : reportColumns) {
            if (columnExists(tableName, columnName)) {
                continue;
            }
            entityManager.createNativeQuery(
                    "ALTER TABLE " + tableName
                            + " ADD COLUMN " + columnName + " double precision DEFAULT 0")
                    .executeUpdate();
        }
    }

    private void updateReportViews() throws Exception {
        if (viewUsesSurveyArea("survey_resurvey_report_view")
                && viewUsesSurveyArea("district_survey_resurvey_report_view")) {
            return;
        }
        String sql = StreamUtils.copyToString(
                new ClassPathResource("sql/survey-area-report-views.sql").getInputStream(),
                StandardCharsets.UTF_8);
        for (String statement : sql.split(";")) {
            String trimmed = statement.trim();
            if (!trimmed.isEmpty()) {
                entityManager.createNativeQuery(trimmed).executeUpdate();
            }
        }
    }

    private boolean viewUsesSurveyArea(String viewName) {
        Object definition = entityManager.createNativeQuery(
                        "SELECT pg_get_viewdef('public." + viewName + "'::regclass, true)")
                .getSingleResult();
        return definition != null && definition.toString().contains("area_map1_generated");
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
