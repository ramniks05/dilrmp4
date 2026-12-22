package in.gov.dilrmp.configs;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DistrictMisComponentPermissionSchemaUpdater implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(DistrictMisComponentPermissionSchemaUpdater.class);

    private static final String[] COMPONENT_COLUMNS = {
            "allow_decrease_tehsils_villages",
            "allow_decrease_clr",
            "allow_decrease_map_digitization",
            "allow_decrease_mrr",
            "allow_decrease_survey",
            "allow_decrease_ercms",
            "allow_decrease_aadhaar",
            "allow_decrease_legacy_digitization",
            "allow_decrease_legacy_revenue",
            "allow_decrease_sro"
    };

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            for (String column : COMPONENT_COLUMNS) {
                entityManager.createNativeQuery(
                        "ALTER TABLE district_mis_data_entry_permission ADD COLUMN IF NOT EXISTS "
                                + column + " boolean NOT NULL DEFAULT false")
                        .executeUpdate();
            }
            entityManager.createNativeQuery(
                    "CREATE TABLE IF NOT EXISTS district_mis_field_permission ("
                            + "permission_id bigint NOT NULL, "
                            + "field_name varchar(80) NOT NULL, "
                            + "PRIMARY KEY (permission_id, field_name))")
                    .executeUpdate();
            entityManager.createNativeQuery(
                    "UPDATE district_mis_data_entry_permission SET "
                            + "allow_decrease_tehsils_villages = true, "
                            + "allow_decrease_clr = true, "
                            + "allow_decrease_map_digitization = true, "
                            + "allow_decrease_mrr = true, "
                            + "allow_decrease_survey = true, "
                            + "allow_decrease_ercms = true, "
                            + "allow_decrease_aadhaar = true, "
                            + "allow_decrease_legacy_digitization = true, "
                            + "allow_decrease_legacy_revenue = true, "
                            + "allow_decrease_sro = true "
                            + "WHERE allow_decrease = true "
                            + "AND decrease_allowed_until IS NOT NULL "
                            + "AND decrease_allowed_until > NOW() "
                            + "AND allow_decrease_tehsils_villages = false "
                            + "AND allow_decrease_clr = false "
                            + "AND allow_decrease_map_digitization = false "
                            + "AND allow_decrease_mrr = false "
                            + "AND allow_decrease_survey = false "
                            + "AND allow_decrease_ercms = false "
                            + "AND allow_decrease_aadhaar = false "
                            + "AND allow_decrease_legacy_digitization = false "
                            + "AND allow_decrease_legacy_revenue = false "
                            + "AND allow_decrease_sro = false")
                    .executeUpdate();
        } catch (Exception e) {
            logger.error("Failed to update district MIS component permission columns", e);
        }
    }
}
