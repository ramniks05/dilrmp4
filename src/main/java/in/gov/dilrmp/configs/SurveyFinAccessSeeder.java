package in.gov.dilrmp.configs;

import in.gov.dilrmp.models.user.Role;
import in.gov.dilrmp.models.user.User;
import in.gov.dilrmp.repositories.user.RoleRepository;
import in.gov.dilrmp.repositories.user.UserRepositry;
import in.gov.dilrmp.utils.SecurityUtils;
import in.gov.dilrmp.utils.UserUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Ensures the Survey Finance role and the SURVEYFIN login exist.
 * The password is stored with the same SHA-256 hash the login already checks for FINANCE.
 */
@Component
@Order(21)
public class SurveyFinAccessSeeder implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(SurveyFinAccessSeeder.class);

    public static final String SURVEYFIN_USERNAME = "SURVEYFIN";

    private final RoleRepository roleRepository;
    private final UserRepositry userRepositry;

    public SurveyFinAccessSeeder(RoleRepository roleRepository, UserRepositry userRepositry) {
        this.roleRepository = roleRepository;
        this.userRepositry = userRepositry;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            roleRepository.findByRoleName(Role.USER_ROLE_SURVEY_FIN).orElseGet(() -> {
                Role role = new Role();
                role.setRoleName(Role.USER_ROLE_SURVEY_FIN);
                role.setRoleDescription("SUR_FIN");
                return roleRepository.save(role);
            });
        } catch (RuntimeException ex) {
            logger.warn("Survey Finance role row was not saved: {}", ex.getMessage());
        }

        User user = userRepositry.getUserByUsername(SURVEYFIN_USERNAME);
        if (user == null) {
            user = new User();
            user.setUserName(SURVEYFIN_USERNAME);
            user.setLastPasswordChangeDate(LocalDateTime.now());
        }
        boolean roleReady = Role.USER_ROLE_SURVEY_FIN.equals(user.getRoleId());
        if (roleReady && user.isActive() && !user.isBlock()) {
            return;
        }
        user.setPassword(SecurityUtils.hashWithSHA256(UserUtility.SURVEYFIN_DEFAULT_PASSWORD));
        user.setRoleId(Role.USER_ROLE_SURVEY_FIN);
        user.setActive(true);
        user.setBlock(false);
        user.setBlockTime(null);
        if (user.getLastPasswordChangeDate() == null) {
            user.setLastPasswordChangeDate(LocalDateTime.now());
        }
        userRepositry.save(user);
        logger.info("Survey Finance login {} is active with role {}", SURVEYFIN_USERNAME, Role.USER_ROLE_SURVEY_FIN);
    }
}
