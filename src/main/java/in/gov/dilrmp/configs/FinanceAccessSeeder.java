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
 * Ensures the Finance role and the FINANCE login exist.
 * An existing FINANCE account is corrected when its role is not ROLE_FINANCE or the account is locked.
 */
@Component
@Order(20)
public class FinanceAccessSeeder implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(FinanceAccessSeeder.class);

    public static final String FINANCE_USERNAME = "FINANCE";

    private final RoleRepository roleRepository;
    private final UserRepositry userRepositry;

    public FinanceAccessSeeder(RoleRepository roleRepository, UserRepositry userRepositry) {
        this.roleRepository = roleRepository;
        this.userRepositry = userRepositry;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            roleRepository.findByRoleName(Role.USER_ROLE_FINANCE).orElseGet(() -> {
                Role role = new Role();
                role.setRoleName(Role.USER_ROLE_FINANCE);
                role.setRoleDescription("Finance");
                return roleRepository.save(role);
            });
        } catch (RuntimeException ex) {
            logger.warn("Finance role row was not saved: {}", ex.getMessage());
        }

        User user = userRepositry.getUserByUsername(FINANCE_USERNAME);
        if (user == null) {
            user = new User();
            user.setUserName(FINANCE_USERNAME);
            user.setLastPasswordChangeDate(LocalDateTime.now());
        }
        boolean roleReady = Role.USER_ROLE_FINANCE.equals(user.getRoleId());
        if (roleReady && user.isActive() && !user.isBlock()) {
            return;
        }
        user.setPassword(SecurityUtils.hashWithSHA256(UserUtility.FINANCE_DEFAULT_PASSWORD));
        user.setRoleId(Role.USER_ROLE_FINANCE);
        // is_active = true (account enabled). The separate active column stays
        // false; that flag tracks a live session, not whether the account exists.
        user.setActive(true);
        user.setBlock(false);
        user.setBlockTime(null);
        if (user.getLastPasswordChangeDate() == null) {
            user.setLastPasswordChangeDate(LocalDateTime.now());
        }
        userRepositry.save(user);
        logger.info("Finance login {} is active with role {}", FINANCE_USERNAME, Role.USER_ROLE_FINANCE);
    }
}
