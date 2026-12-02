package in.gov.dilrmp.services.DataEntryForm;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionStatus;
import in.gov.dilrmp.models.dataEntryModel.MisPermissionAllowLog;
import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import in.gov.dilrmp.models.dataEntryModel.StateIgrMisDataEntryPermission;
import in.gov.dilrmp.models.dataEntryModel.StateIgrMisPermissionView;
import in.gov.dilrmp.models.igr.Igr;
import in.gov.dilrmp.models.user.Role;
import in.gov.dilrmp.models.user.User;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.MisPermissionAllowLogRepository;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.StateIgrMisDataEntryPermissionRepository;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import in.gov.dilrmp.repositories.igr.IgrRepositry;
import in.gov.dilrmp.utils.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class StateIgrMisDataEntryPermissionService {

    public static final int DECREASE_PERMISSION_HOURS = 24;

    @Autowired
    private StateIgrMisDataEntryPermissionRepository permissionRepository;

    @Autowired
    private StateRepositry stateRepositry;

    @Autowired
    private MisPermissionAllowLogRepository allowLogRepository;

    @Autowired
    private MisPermissionAuditLogService auditLogService;

    @Autowired
    private IgrRepositry igrRepositry;

    public boolean isStateMisDecreaseAllowed(Long stateId) {
        return getStateMisPermissionStatus(stateId).isAllowDecrease();
    }

    public boolean isIgrMisDecreaseAllowed(Long stateId) {
        return getIgrMisPermissionStatus(stateId).isAllowDecrease();
    }

    public DistrictMISPermissionStatus getStateMisPermissionStatus(Long stateId) {
        if (stateId == null) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        return permissionRepository.findByState_Id(stateId)
                .map(this::resolveStateMisPermission)
                .orElse(DistrictMISPermissionStatus.increaseOnly());
    }

    public DistrictMISPermissionStatus getIgrMisPermissionStatus(Long stateId) {
        if (stateId == null) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        return permissionRepository.findByState_Id(stateId)
                .map(this::resolveIgrMisPermission)
                .orElse(DistrictMISPermissionStatus.increaseOnly());
    }

    public StateIgrMisPermissionView getPermissionView(Long stateId) {
        State state = stateRepositry.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found for ID: " + stateId));
        DistrictMISPermissionStatus stateStatus = getStateMisPermissionStatus(stateId);
        DistrictMISPermissionStatus igrStatus = getIgrMisPermissionStatus(stateId);

        StateIgrMisPermissionView view = new StateIgrMisPermissionView();
        view.setStateId(state.getId());
        view.setStateName(state.getName());
        view.setStateMisAllowDecrease(stateStatus.isAllowDecrease());
        view.setIgrMisAllowDecrease(igrStatus.isAllowDecrease());
        view.setStateMisPermissionLabel(buildPermissionTypeLabel(stateStatus));
        view.setIgrMisPermissionLabel(buildPermissionTypeLabel(igrStatus));
        return view;
    }

    /**
     * Updates only the permission flags for the selected state.
     * Increase and Decrease lasts 24 hours. Existing MIS data rows are not changed.
     */
    @Transactional
    public void savePermissions(Long stateId, boolean stateMisAllowDecrease, boolean igrMisAllowDecrease) {
        State state = stateRepositry.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("State not found for ID: " + stateId));

        StateIgrMisDataEntryPermission permission = permissionRepository.findByState_Id(stateId)
                .orElseGet(StateIgrMisDataEntryPermission::new);
        if (permission.getState() == null) {
            permission.setState(state);
        }
        LocalDateTime now = DateUtils.getCurrentLocalDateTime();
        boolean previousStateActive = isWindowActive(permission.isStateMisAllowDecrease(), permission.getStateMisDecreaseAllowedUntil(), now);
        boolean previousIgrActive = isWindowActive(permission.isIgrMisAllowDecrease(), permission.getIgrMisDecreaseAllowedUntil(), now);
        applyWindow(permission, stateMisAllowDecrease, true, now);
        applyWindow(permission, igrMisAllowDecrease, false, now);
        permissionRepository.save(permission);
        recordAdminChange(state, true, previousStateActive, stateMisAllowDecrease);
        recordAdminChange(state, false, previousIgrActive, igrMisAllowDecrease);
    }

    public List<MisPermissionAllowLog> getAllowLogs(Long stateId) {
        if (stateId == null) {
            return List.of();
        }
        return allowLogRepository.findByState_IdOrderByAllowedOnDesc(stateId);
    }

    @Transactional
    public int expireDecreasePermissions() {
        LocalDateTime now = DateUtils.getCurrentLocalDateTime();
        int expired = 0;
        List<StateIgrMisDataEntryPermission> stateExpired = permissionRepository
                .findByStateMisAllowDecreaseTrueAndStateMisDecreaseAllowedUntilBefore(now);
        for (StateIgrMisDataEntryPermission permission : stateExpired) {
            recordExpiry(permission, true);
            permission.setStateMisAllowDecrease(false);
            permission.setStateMisDecreaseAllowedUntil(null);
            permissionRepository.save(permission);
            expired++;
        }
        List<StateIgrMisDataEntryPermission> igrExpired = permissionRepository
                .findByIgrMisAllowDecreaseTrueAndIgrMisDecreaseAllowedUntilBefore(now);
        for (StateIgrMisDataEntryPermission permission : igrExpired) {
            recordExpiry(permission, false);
            permission.setIgrMisAllowDecrease(false);
            permission.setIgrMisDecreaseAllowedUntil(null);
            permissionRepository.save(permission);
            expired++;
        }
        return expired;
    }

    private void applyWindow(StateIgrMisDataEntryPermission permission, boolean allowDecrease, boolean stateMis, LocalDateTime now) {
        if (stateMis) {
            if (allowDecrease) {
                permission.setStateMisAllowDecrease(true);
                permission.setStateMisDecreaseAllowedUntil(now.plusHours(DECREASE_PERMISSION_HOURS));
            } else {
                permission.setStateMisAllowDecrease(false);
                permission.setStateMisDecreaseAllowedUntil(null);
            }
        } else if (allowDecrease) {
            permission.setIgrMisAllowDecrease(true);
            permission.setIgrMisDecreaseAllowedUntil(now.plusHours(DECREASE_PERMISSION_HOURS));
        } else {
            permission.setIgrMisAllowDecrease(false);
            permission.setIgrMisDecreaseAllowedUntil(null);
        }
    }

    private DistrictMISPermissionStatus resolveStateMisPermission(StateIgrMisDataEntryPermission permission) {
        if (!permission.isStateMisAllowDecrease()) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        if (permission.getStateMisDecreaseAllowedUntil() == null
                || DateUtils.getCurrentLocalDateTime().isAfter(permission.getStateMisDecreaseAllowedUntil())) {
            recordExpiry(permission, true);
            permission.setStateMisAllowDecrease(false);
            permission.setStateMisDecreaseAllowedUntil(null);
            permissionRepository.save(permission);
            return DistrictMISPermissionStatus.increaseOnlyExpired();
        }
        return activeStatus(permission.getStateMisDecreaseAllowedUntil());
    }

    private DistrictMISPermissionStatus resolveIgrMisPermission(StateIgrMisDataEntryPermission permission) {
        if (!permission.isIgrMisAllowDecrease()) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        if (permission.getIgrMisDecreaseAllowedUntil() == null
                || DateUtils.getCurrentLocalDateTime().isAfter(permission.getIgrMisDecreaseAllowedUntil())) {
            recordExpiry(permission, false);
            permission.setIgrMisAllowDecrease(false);
            permission.setIgrMisDecreaseAllowedUntil(null);
            permissionRepository.save(permission);
            return DistrictMISPermissionStatus.increaseOnlyExpired();
        }
        return activeStatus(permission.getIgrMisDecreaseAllowedUntil());
    }

    private DistrictMISPermissionStatus activeStatus(LocalDateTime until) {
        return new DistrictMISPermissionStatus(true, until, DateUtils.formatDisplayDateTime(until), false);
    }

    private void recordAdminChange(State state, boolean stateMis, boolean previouslyActive, boolean nowActive) {
        String action = MisPermissionAuditLogService.actionForAdminChange(previouslyActive, nowActive);
        if (action == null || state == null) {
            return;
        }
        auditLogService.record(
                state.getId(),
                state.getName(),
                null,
                null,
                stateMis ? usernameOf(state.getMuser()) : igrUsernames(state.getId(), state.getMuser()),
                stateMis ? MisPermissionAuditLog.STATE_MIS : MisPermissionAuditLog.IGR_MIS,
                MisPermissionAuditLogService.statusLabel(previouslyActive),
                MisPermissionAuditLogService.statusLabel(nowActive),
                action,
                auditLogService.currentAdminName());
    }

    private void recordExpiry(StateIgrMisDataEntryPermission permission, boolean stateMis) {
        State state = permission.getState();
        if (state == null) {
            return;
        }
        auditLogService.record(
                state.getId(),
                state.getName(),
                null,
                null,
                stateMis ? usernameOf(state.getMuser()) : igrUsernames(state.getId(), state.getMuser()),
                stateMis ? MisPermissionAuditLog.STATE_MIS : MisPermissionAuditLog.IGR_MIS,
                MisPermissionAuditLog.STATUS_INCREASE_AND_DECREASE,
                MisPermissionAuditLog.STATUS_INCREASE_ONLY,
                MisPermissionAuditLog.ACTION_DECREASE,
                MisPermissionAuditLog.SYSTEM_USER);
    }

    private boolean isWindowActive(boolean allowDecrease, LocalDateTime until, LocalDateTime now) {
        return allowDecrease && until != null && !now.isAfter(until);
    }

    private String igrUsernames(Long stateId, User stateUser) {
        try {
            List<Igr> igrs = igrRepositry.findIgrUsersByStateAndRole(Role.USER_ROLE_IGR, stateId);
            String names = igrs.stream()
                    .map(Igr::getUser)
                    .map(this::usernameOf)
                    .filter(name -> name != null && !name.isBlank())
                    .distinct()
                    .reduce((left, right) -> left + ", " + right)
                    .orElse(null);
            if (names != null) {
                return names;
            }
        } catch (Exception ignored) {
            // Fall back to the state login when the IGR user cannot be read.
        }
        return usernameOf(stateUser);
    }

    private String usernameOf(User user) {
        if (user == null || user.getUserName() == null || user.getUserName().isBlank()) {
            return null;
        }
        return user.getUserName();
    }

    private String buildPermissionTypeLabel(DistrictMISPermissionStatus status) {
        if (status.isAllowDecrease()) {
            return "Increase & Decrease (until " + status.getDecreaseAllowedUntilDisplay() + ")";
        }
        return "Increase Only";
    }
}
