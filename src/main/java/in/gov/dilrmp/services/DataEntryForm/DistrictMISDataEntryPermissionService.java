package in.gov.dilrmp.services.DataEntryForm;

import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISDataEntryPermission;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionRow;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionStatus;
import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import in.gov.dilrmp.models.user.User;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.DistrictMISDataEntryPermissionRepository;
import in.gov.dilrmp.services.administrativeBoundry.DistrictService;
import in.gov.dilrmp.utils.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DistrictMISDataEntryPermissionService {

    public static final int DECREASE_PERMISSION_HOURS = 24;

    @Autowired
    private DistrictMISDataEntryPermissionRepository permissionRepository;

    @Autowired
    private DistrictService districtService;

    @Autowired
    private MisPermissionAuditLogService auditLogService;

    public boolean isDecreaseAllowed(Long districtId) {
        return getPermissionStatus(districtId).isAllowDecrease();
    }

    public DistrictMISPermissionStatus getPermissionStatus(Long districtId) {
        if (districtId == null) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        return permissionRepository.findByDistrictId(districtId)
                .map(this::resolveActivePermission)
                .orElse(DistrictMISPermissionStatus.increaseOnly());
    }

    public List<DistrictMISPermissionRow> getPermissionRowsForState(Long stateId) {
        List<District> districts = districtService.findAllDistrictByStateID(stateId);
        Map<Long, DistrictMISDataEntryPermission> permissionByDistrictId = permissionRepository.findByDistrict_State_Id(stateId).stream()
                .collect(Collectors.toMap(p -> p.getDistrict().getId(), p -> p));

        return districts.stream()
                .map(d -> {
                    DistrictMISDataEntryPermission permission = permissionByDistrictId.get(d.getId());
                    DistrictMISPermissionStatus status = permission != null
                            ? resolveActivePermission(permission)
                            : DistrictMISPermissionStatus.increaseOnly();
                    return new DistrictMISPermissionRow(
                            d.getId(),
                            d.getName(),
                            status.isAllowDecrease(),
                            buildPermissionTypeLabel(status));
                })
                .sorted(Comparator.comparing(DistrictMISPermissionRow::getDistrictName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    @Transactional
    public void savePermissionsForState(Long stateId, List<Long> allowDecreaseDistrictIds) {
        Set<Long> allowed = allowDecreaseDistrictIds == null
                ? Collections.emptySet()
                : new HashSet<>(allowDecreaseDistrictIds);

        List<District> districts = districtService.findAllDistrictByStateID(stateId);
        Map<Long, DistrictMISDataEntryPermission> existingByDistrictId = permissionRepository.findByDistrict_State_Id(stateId).stream()
                .collect(Collectors.toMap(p -> p.getDistrict().getId(), p -> p));

        LocalDateTime now = DateUtils.getCurrentLocalDateTime();
        String modifiedBy = auditLogService.currentAdminName();

        for (District district : districts) {
            DistrictMISDataEntryPermission permission = existingByDistrictId.get(district.getId());
            if (permission == null) {
                permission = new DistrictMISDataEntryPermission();
                permission.setDistrict(district);
            }
            boolean previouslyActive = isDecreaseWindowActive(permission, now);
            boolean nowActive = allowed.contains(district.getId());
            String action = MisPermissionAuditLogService.actionForAdminChange(previouslyActive, nowActive);
            if (nowActive) {
                permission.setAllowDecrease(true);
                permission.setDecreaseAllowedUntil(now.plusHours(DECREASE_PERMISSION_HOURS));
            } else {
                permission.setAllowDecrease(false);
                permission.setDecreaseAllowedUntil(null);
            }
            permissionRepository.save(permission);
            if (action != null) {
                State state = district.getState();
                auditLogService.record(
                        state != null ? state.getId() : stateId,
                        state != null ? state.getName() : "",
                        district.getId(),
                        district.getName(),
                        usernameOf(district.getMuser()),
                        MisPermissionAuditLog.DISTRICT_MIS,
                        MisPermissionAuditLogService.statusLabel(previouslyActive),
                        MisPermissionAuditLogService.statusLabel(nowActive),
                        action,
                        modifiedBy);
            }
        }
    }

    @Transactional
    public int expireDecreasePermissions() {
        LocalDateTime now = DateUtils.getCurrentLocalDateTime();
        List<DistrictMISDataEntryPermission> expired = permissionRepository
                .findByAllowDecreaseTrueAndDecreaseAllowedUntilBefore(now);
        for (DistrictMISDataEntryPermission permission : expired) {
            recordExpiry(permission);
            revertToIncreaseOnly(permission);
            permissionRepository.save(permission);
        }
        return expired.size();
    }

    private DistrictMISPermissionStatus resolveActivePermission(DistrictMISDataEntryPermission permission) {
        if (!permission.isAllowDecrease()) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        if (permission.getDecreaseAllowedUntil() == null
                || DateUtils.getCurrentLocalDateTime().isAfter(permission.getDecreaseAllowedUntil())) {
            recordExpiry(permission);
            revertToIncreaseOnly(permission);
            permissionRepository.save(permission);
            return DistrictMISPermissionStatus.increaseOnlyExpired();
        }
        return new DistrictMISPermissionStatus(
                true,
                permission.getDecreaseAllowedUntil(),
                DateUtils.formatDisplayDateTime(permission.getDecreaseAllowedUntil()),
                false);
    }

    private void revertToIncreaseOnly(DistrictMISDataEntryPermission permission) {
        permission.setAllowDecrease(false);
        permission.setDecreaseAllowedUntil(null);
    }

    private void recordExpiry(DistrictMISDataEntryPermission permission) {
        District district = permission.getDistrict();
        State state = district != null ? district.getState() : null;
        auditLogService.record(
                state != null ? state.getId() : null,
                state != null ? state.getName() : "",
                district != null ? district.getId() : null,
                district != null ? district.getName() : null,
                district != null ? usernameOf(district.getMuser()) : null,
                MisPermissionAuditLog.DISTRICT_MIS,
                MisPermissionAuditLog.STATUS_INCREASE_AND_DECREASE,
                MisPermissionAuditLog.STATUS_INCREASE_ONLY,
                MisPermissionAuditLog.ACTION_DECREASE,
                MisPermissionAuditLog.SYSTEM_USER);
    }

    private boolean isDecreaseWindowActive(DistrictMISDataEntryPermission permission, LocalDateTime now) {
        return permission.isAllowDecrease()
                && permission.getDecreaseAllowedUntil() != null
                && !now.isAfter(permission.getDecreaseAllowedUntil());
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
