package in.gov.dilrmp.configs;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;

@Component
public class SurveyNotStartedSchemaUpdater implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(SurveyNotStartedSchemaUpdater.class);

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            entityManager.createNativeQuery(
                    "ALTER TABLE district_mis_data_entry "
                            + "ADD COLUMN IF NOT EXISTS area_subdivision_survey_not_started double precision DEFAULT 0.0")
                    .executeUpdate();
            entityManager.createNativeQuery(
                    "ALTER TABLE districtmisdata_entry_backup "
                            + "ADD COLUMN IF NOT EXISTS area_sub_division_survey_sanction_not_started double precision")
                    .executeUpdate();
            String sql = StreamUtils.copyToString(
                    new ClassPathResource("sql/survey-not-started-views.sql").getInputStream(),
                    StandardCharsets.UTF_8);
            for (String statement : sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    entityManager.createNativeQuery(trimmed).executeUpdate();
                }
            }
            logger.info("Survey not-started Sub-Division column and report views are up to date.");
        } catch (Exception ex) {
            logger.warn("Could not update survey not-started Sub-Division schema: {}", ex.getMessage());
        }
    }
}
