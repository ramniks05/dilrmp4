package in.gov.dilrmp.services.DataEntryForm;

import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.MisPermissionAuditLogRepository;
import in.gov.dilrmp.utils.DateUtils;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class MisPermissionAuditLogService {

    @Autowired
    private MisPermissionAuditLogRepository auditLogRepository;

    @Autowired
    private LoogedInUserUtility loogedInUserUtility;

    /**
     * Inserts one history row. Existing rows are never updated or deleted.
     * This method does not read or write MIS data-entry tables.
     */
    @Transactional
    public void record(Long stateId,
                       String stateName,
                       Long districtId,
                       String districtName,
                       String username,
                       String permissionType,
                       String previousStatus,
                       String newStatus,
                       String action,
                       String modifiedBy) {
        MisPermissionAuditLog row = new MisPermissionAuditLog();
        row.setStateId(stateId);
        row.setStateName(stateName == null ? "" : stateName);
        row.setDistrictId(districtId);
        row.setDistrictName(districtName);
        row.setUsername(username);
        row.setPermissionType(permissionType);
        row.setPreviousStatus(previousStatus);
        row.setNewStatus(newStatus);
        row.setAction(action);
        row.setModifiedBy(modifiedBy == null || modifiedBy.isBlank() ? MisPermissionAuditLog.SYSTEM_USER : modifiedBy);
        row.setModifiedOn(DateUtils.getCurrentLocalDateTime());
        auditLogRepository.save(row);
    }

    public String currentAdminName() {
        try {
            if (loogedInUserUtility.getLoggedinUser() != null
                    && loogedInUserUtility.getLoggedinUser().getUser() != null
                    && loogedInUserUtility.getLoggedinUser().getUser().getUserName() != null) {
                return loogedInUserUtility.getLoggedinUser().getUser().getUserName();
            }
        } catch (Exception ignored) {
            // Fall back to the authentication name.
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getName() != null && !authentication.getName().isBlank()) {
            return authentication.getName();
        }
        return "ADMIN";
    }

    public List<MisPermissionAuditLog> search(String stateId, String query, String fromDate, String toDate) {
        Long parsedStateId = parseLong(stateId);
        if (parsedStateId == null) {
            parsedStateId = -1L;
        }
        String q = query == null ? "" : query.trim();
        LocalDateTime fromOn = startOfDay(fromDate);
        if (fromOn == null) {
            fromOn = LocalDateTime.of(1900, 1, 1, 0, 0);
        }
        LocalDateTime toOn = startOfNextDay(toDate);
        if (toOn == null) {
            toOn = LocalDateTime.of(9999, 12, 31, 0, 0);
        }
        return auditLogRepository.search(parsedStateId, q, fromOn, toOn);
    }

    /**
     * Allow when Increase &amp; Decrease is newly granted.
     * Revoke when an admin returns it to Increase Only.
     * Increase when an already active Increase &amp; Decrease window is renewed.
     * No row is written when the status does not change.
     */
    public static String actionForAdminChange(boolean previouslyActive, boolean nowActive) {
        if (!previouslyActive && nowActive) {
            return MisPermissionAuditLog.ACTION_ALLOW;
        }
        if (previouslyActive && !nowActive) {
            return MisPermissionAuditLog.ACTION_REVOKE;
        }
        if (previouslyActive && nowActive) {
            return MisPermissionAuditLog.ACTION_INCREASE;
        }
        return null;
    }

    public static String statusLabel(boolean allowDecrease) {
        return allowDecrease
                ? MisPermissionAuditLog.STATUS_INCREASE_AND_DECREASE
                : MisPermissionAuditLog.STATUS_INCREASE_ONLY;
    }

    private static Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDateTime startOfDay(String value) {
        LocalDate date = parseDate(value);
        return date == null ? null : date.atStartOfDay();
    }

    private static LocalDateTime startOfNextDay(String value) {
        LocalDate date = parseDate(value);
        return date == null ? null : date.plusDays(1).atStartOfDay();
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
