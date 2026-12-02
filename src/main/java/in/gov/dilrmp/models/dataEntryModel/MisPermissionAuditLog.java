package in.gov.dilrmp.models.dataEntryModel;

import in.gov.dilrmp.utils.DateUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Append-only history of MIS data-entry permission changes.
 * A row never updates existing MIS figures and is never deleted when a permission is revoked.
 */
@Getter
@Setter
@Entity
@Table(name = "mis_permission_audit_log")
public class MisPermissionAuditLog {

    public static final String DISTRICT_MIS = "District MIS Data Entry";
    public static final String STATE_MIS = "State MIS Data Entry";
    public static final String IGR_MIS = "IGR MIS Data Entry";

    public static final String STATUS_INCREASE_ONLY = "Increase Only";
    public static final String STATUS_INCREASE_AND_DECREASE = "Increase & Decrease";

    public static final String ACTION_ALLOW = "Allow";
    public static final String ACTION_REVOKE = "Revoke";
    public static final String ACTION_INCREASE = "Increase";
    public static final String ACTION_DECREASE = "Decrease";

    public static final String SYSTEM_USER = "SYSTEM";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_id")
    private Long stateId;

    @Column(name = "state_name", length = 200)
    private String stateName;

    @Column(name = "district_id")
    private Long districtId;

    @Column(name = "district_name", length = 200)
    private String districtName;

    @Column(name = "username", length = 200)
    private String username;

    @Column(name = "permission_type", nullable = false, length = 80)
    private String permissionType;

    @Column(name = "previous_status", nullable = false, length = 80)
    private String previousStatus;

    @Column(name = "new_status", nullable = false, length = 80)
    private String newStatus;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Column(name = "modified_by", nullable = false, length = 150)
    private String modifiedBy;

    @Column(name = "modified_on", nullable = false)
    private LocalDateTime modifiedOn;

    public String getModifiedOnDisplay() {
        return DateUtils.formatDisplayDateTime(modifiedOn);
    }

    public String getDistrictNameDisplay() {
        return districtName == null || districtName.isBlank() ? "—" : districtName;
    }

    public String getUsernameDisplay() {
        return username == null || username.isBlank() ? "—" : username;
    }
}
