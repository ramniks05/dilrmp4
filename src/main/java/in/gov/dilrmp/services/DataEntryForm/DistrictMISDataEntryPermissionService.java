package in.gov.dilrmp.services.DataEntryForm;

import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISDataEntryPermission;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionRow;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISPermissionStatus;
import in.gov.dilrmp.models.dataEntryModel.DistrictMisComponent;
import in.gov.dilrmp.models.dataEntryModel.DistrictMisRestrictedField;
import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import in.gov.dilrmp.models.user.User;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.DistrictMISDataEntryPermissionRepository;
import in.gov.dilrmp.services.administrativeBoundry.DistrictService;
import in.gov.dilrmp.utils.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    public boolean isFieldDecreaseAllowed(Long districtId, String propertyName) {
        return getPermissionStatus(districtId).isFieldDecreaseAllowed(propertyName);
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
                            buildPermissionTypeLabel(status),
                            fieldMap(status));
                })
                .sorted(Comparator.comparing(DistrictMISPermissionRow::getDistrictName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    @Transactional
    public void savePermissionsForState(Long stateId, List<String> fieldPermissions) {
        Map<Long, Set<String>> allowedByDistrict = parseFieldPermissions(fieldPermissions);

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
            applyLegacyFieldExpansionIfNeeded(permission, now);

            Set<String> previouslyAllowed = isDecreaseWindowActive(permission, now)
                    ? permission.allowedFieldNames()
                    : Collections.<String>emptySet();
            Set<String> nowAllowed = allowedByDistrict.containsKey(district.getId())
                    ? allowedByDistrict.get(district.getId())
                    : Collections.<String>emptySet();

            for (DistrictMisRestrictedField field : DistrictMisRestrictedField.visible()) {
                boolean previouslyActive = previouslyAllowed.contains(field.getPropertyName());
                boolean nowActive = nowAllowed.contains(field.getPropertyName());
                String action = MisPermissionAuditLogService.actionForAdminChange(previouslyActive, nowActive);
                if (action != null) {
                    State state = district.getState();
                    auditLogService.record(
                            state != null ? state.getId() : stateId,
                            state != null ? state.getName() : "",
                            district.getId(),
                            district.getName(),
                            usernameOf(district.getMuser()),
                            MisPermissionAuditLog.DISTRICT_MIS + " - [" + field.getQuestionNo() + "] " + field.getPropertyName(),
                            MisPermissionAuditLogService.statusLabel(previouslyActive),
                            MisPermissionAuditLogService.statusLabel(nowActive),
                            action,
                            modifiedBy);
                }
            }

            permission.setAllowedFieldNames(nowAllowed);
            boolean anyAllowed = !nowAllowed.isEmpty();
            permission.setAllowDecrease(anyAllowed);
            permission.setDecreaseAllowedUntil(anyAllowed ? now.plusHours(DECREASE_PERMISSION_HOURS) : null);
            permissionRepository.save(permission);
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
        applyLegacyFieldExpansionIfNeeded(permission, DateUtils.getCurrentLocalDateTime());
        if (!permission.isAllowDecrease() && permission.allowedFieldNames().isEmpty()) {
            return DistrictMISPermissionStatus.increaseOnly();
        }
        if (permission.getDecreaseAllowedUntil() == null
                || DateUtils.getCurrentLocalDateTime().isAfter(permission.getDecreaseAllowedUntil())) {
            recordExpiry(permission);
            revertToIncreaseOnly(permission);
            permissionRepository.save(permission);
            return DistrictMISPermissionStatus.increaseOnlyExpired();
        }
        Set<String> allowed = permission.allowedFieldNames();
        return new DistrictMISPermissionStatus(
                !allowed.isEmpty(),
                permission.getDecreaseAllowedUntil(),
                DateUtils.formatDisplayDateTime(permission.getDecreaseAllowedUntil()),
                false,
                allowed);
    }

    private void applyLegacyFieldExpansionIfNeeded(DistrictMISDataEntryPermission permission, LocalDateTime now) {
        if (permission.getDecreaseAllowedUntil() == null || now.isAfter(permission.getDecreaseAllowedUntil())) {
            return;
        }
        if (!permission.allowedFieldNames().isEmpty()) {
            return;
        }
        if (permission.anyComponentAllowed()) {
            permission.expandComponentFlagsToFields();
            permissionRepository.save(permission);
            return;
        }
        if (permission.isAllowDecrease()) {
            permission.setAllComponents(true);
            permission.expandComponentFlagsToFields();
            permissionRepository.save(permission);
        }
    }

    private void revertToIncreaseOnly(DistrictMISDataEntryPermission permission) {
        permission.setAllowDecrease(false);
        permission.setDecreaseAllowedUntil(null);
        permission.setAllComponents(false);
        permission.setAllowedFieldNames(Collections.<String>emptySet());
    }

    private void recordExpiry(DistrictMISDataEntryPermission permission) {
        District district = permission.getDistrict();
        State state = district != null ? district.getState() : null;
        Set<String> allowed = permission.allowedFieldNames();
        for (DistrictMisRestrictedField field : DistrictMisRestrictedField.visible()) {
            if (!allowed.contains(field.getPropertyName())) {
                continue;
            }
            auditLogService.record(
                    state != null ? state.getId() : null,
                    state != null ? state.getName() : "",
                    district != null ? district.getId() : null,
                    district != null ? district.getName() : null,
                    district != null ? usernameOf(district.getMuser()) : null,
                    MisPermissionAuditLog.DISTRICT_MIS + " - [" + field.getQuestionNo() + "] " + field.getPropertyName(),
                    MisPermissionAuditLog.STATUS_INCREASE_AND_DECREASE,
                    MisPermissionAuditLog.STATUS_INCREASE_ONLY,
                    MisPermissionAuditLog.ACTION_DECREASE,
                    MisPermissionAuditLog.SYSTEM_USER);
        }
    }

    private boolean isDecreaseWindowActive(DistrictMISDataEntryPermission permission, LocalDateTime now) {
        return (permission.isAllowDecrease() || !permission.allowedFieldNames().isEmpty() || permission.anyComponentAllowed())
                && permission.getDecreaseAllowedUntil() != null
                && !now.isAfter(permission.getDecreaseAllowedUntil());
    }

    private Map<Long, Set<String>> parseFieldPermissions(List<String> fieldPermissions) {
        Map<Long, Set<String>> allowedByDistrict = new HashMap<Long, Set<String>>();
        if (fieldPermissions == null) {
            return allowedByDistrict;
        }
        for (String raw : fieldPermissions) {
            if (raw == null || !raw.contains(":")) {
                continue;
            }
            String[] parts = raw.split(":", 2);
            try {
                Long districtId = Long.valueOf(parts[0].trim());
                DistrictMisRestrictedField field = DistrictMisRestrictedField.fromProperty(parts[1]);
                if (field == null || field.isHidden()) {
                    continue;
                }
                if (!allowedByDistrict.containsKey(districtId)) {
                    allowedByDistrict.put(districtId, new LinkedHashSet<String>());
                }
                allowedByDistrict.get(districtId).add(field.getPropertyName());
            } catch (NumberFormatException ignored) {
                // Skip malformed checkbox values.
            }
        }
        return allowedByDistrict;
    }

    private Map<String, Boolean> fieldMap(DistrictMISPermissionStatus status) {
        Map<String, Boolean> map = new LinkedHashMap<String, Boolean>();
        Set<String> allowed = status.getDecreaseAllowedFields();
        for (DistrictMisRestrictedField field : DistrictMisRestrictedField.visible()) {
            map.put(field.getPropertyName(), allowed.contains(field.getPropertyName()));
        }
        return map;
    }

    private String usernameOf(User user) {
        if (user == null || user.getUserName() == null || user.getUserName().isBlank()) {
            return null;
        }
        return user.getUserName();
    }

    private String buildPermissionTypeLabel(DistrictMISPermissionStatus status) {
        if (!status.isAllowDecrease()) {
            return "Increase Only";
        }
        if (status.isAllFieldsAllowed()) {
            return "Increase & Decrease (until " + status.getDecreaseAllowedUntilDisplay() + ")";
        }
        int count = 0;
        for (DistrictMisRestrictedField field : DistrictMisRestrictedField.visible()) {
            if (status.getDecreaseAllowedFields().contains(field.getPropertyName())) {
                count++;
            }
        }
        return count + " of " + DistrictMisRestrictedField.visible().size()
                + " questions: Increase & Decrease (until " + status.getDecreaseAllowedUntilDisplay() + ")";
    }
}
