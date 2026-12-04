package in.gov.dilrmp.configs;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class FinanceDilrmp2SchemaUpdater implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(FinanceDilrmp2SchemaUpdater.class);

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            @SuppressWarnings("unchecked")
            List<String> names = entityManager.createNativeQuery(
                    "SELECT con.conname FROM pg_constraint con "
                            + "JOIN pg_class rel ON rel.oid = con.conrelid "
                            + "WHERE rel.relname = 'finance_dilrmp2_expenditure' "
                            + "AND con.contype = 'u' "
                            + "AND pg_get_constraintdef(con.oid) LIKE '%state_id%' "
                            + "AND pg_get_constraintdef(con.oid) LIKE '%serial_no%' "
                            + "AND pg_get_constraintdef(con.oid) NOT LIKE '%component_type_id%'")
                    .getResultList();
            for (String name : names) {
                if (name != null && name.matches("[A-Za-z0-9_]+")) {
                    entityManager.createNativeQuery(
                            "ALTER TABLE finance_dilrmp2_expenditure DROP CONSTRAINT " + name).executeUpdate();
                }
            }
        } catch (Exception ex) {
            logger.warn("Could not relax the DILRMP 2.0 serial number constraint: {}", ex.getMessage());
        }
    }
}
