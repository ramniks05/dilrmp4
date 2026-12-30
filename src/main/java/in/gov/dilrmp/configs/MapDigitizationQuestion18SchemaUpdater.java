package in.gov.dilrmp.configs;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;

@Component
@Order(20)
public class MapDigitizationQuestion18SchemaUpdater implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(MapDigitizationQuestion18SchemaUpdater.class);

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            if (schemaAlreadyUpdated()) {
                return;
            }
            String sql = StreamUtils.copyToString(
                    new ClassPathResource("sql/map-digitization-question-18-views.sql").getInputStream(),
                    StandardCharsets.UTF_8);
            for (String statement : sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    entityManager.createNativeQuery(trimmed).executeUpdate();
                }
            }
            logger.info("Map Digitization Question [18] village count column and report views are ready.");
        } catch (Exception ex) {
            logger.warn("Could not update Map Digitization Question [18] schema: {}", ex.getMessage());
        }
    }

    private boolean schemaAlreadyUpdated() {
        return columnExists("district_mis_data_entry", "villages_updated_based_on_mutation")
                && viewUsesVillageCount("map_digitization_report_view")
                && viewUsesVillageCount("district_map_digitization_report_view");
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

    private boolean viewUsesVillageCount(String viewName) {
        Object definition = entityManager.createNativeQuery(
                        "SELECT pg_get_viewdef('public." + viewName + "'::regclass, true)")
                .getSingleResult();
        return definition != null && definition.toString().contains("villages_updated_based_on_mutation");
    }
}
