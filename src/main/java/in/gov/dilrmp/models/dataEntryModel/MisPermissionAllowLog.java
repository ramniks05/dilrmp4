package in.gov.dilrmp.models.dataEntryModel;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.utils.DateUtils;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * History of Increase &amp; Decrease permissions that an administrator allowed.
 * This row does not change State MIS or IGR MIS data.
 */
@Getter
@Setter
@Entity
@Table(name = "mis_permission_allow_log")
public class MisPermissionAllowLog {

    public static final String STATE_MIS = "State MIS Data Entry";
    public static final String IGR_MIS = "IGR MIS Data Entry";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", nullable = false)
    private State state;

    @Column(name = "permission_type", nullable = false, length = 80)
    private String permissionType;

    @Column(name = "allowed_by", nullable = false, length = 150)
    private String allowedBy;

    @Column(name = "allowed_on", nullable = false)
    private LocalDateTime allowedOn;

    @Column(name = "allowed_until")
    private LocalDateTime allowedUntil;

    public String getAllowedOnDisplay() {
        return DateUtils.formatDisplayDateTime(allowedOn);
    }

    public String getAllowedUntilDisplay() {
        return DateUtils.formatDisplayDateTime(allowedUntil);
    }
}
