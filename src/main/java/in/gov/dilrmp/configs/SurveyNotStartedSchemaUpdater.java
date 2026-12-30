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
            if (viewsAlreadyUseVillageArea()) {
                return;
            }
            String sql = StreamUtils.copyToString(
                    new ClassPathResource("sql/survey-not-started-views.sql").getInputStream(),
                    StandardCharsets.UTF_8);
            for (String statement : sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    entityManager.createNativeQuery(trimmed).executeUpdate();
                }
            }
            logger.info("Survey report views now use Area of Villages Where Survey Sanctioned but Not Started.");
        } catch (Exception ex) {
            logger.warn("Could not update survey not-started report views: {}", ex.getMessage());
        }
    }

    private boolean viewsAlreadyUseVillageArea() {
        return viewUsesVillageArea("survey_resurvey_report_view")
                && viewUsesVillageArea("district_survey_resurvey_report_view");
    }

    private boolean viewUsesVillageArea(String viewName) {
        Object definition = entityManager.createNativeQuery(
                        "SELECT pg_get_viewdef('public." + viewName + "'::regclass, true)")
                .getSingleResult();
        if (definition == null) {
            return false;
        }
        String sql = definition.toString();
        return sql.contains("area_survey_not_started")
                && !sql.contains("area_subdivision_survey_not_started");
    }
}
