package in.gov.dilrmp.models.dataEntryModel;

import in.gov.dilrmp.models.administrativeBoundry.State;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Per-state access to decrease State MIS and IGR MIS values.
 * Saving or clearing this row does not change stored MIS data.
 */
@Getter
@Setter
@Entity
@Table(name = "state_igr_mis_data_entry_permission",
        uniqueConstraints = {@UniqueConstraint(columnNames = {"state_id"})})
public class StateIgrMisDataEntryPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", nullable = false)
    private State state;

    /** When true, State MIS questions [14] and [15] may be decreased until the time below. */
    @Column(name = "state_mis_allow_decrease", nullable = false, columnDefinition = "boolean default false")
    private boolean stateMisAllowDecrease = false;

    @Column(name = "state_mis_decrease_allowed_until")
    private LocalDateTime stateMisDecreaseAllowedUntil;

    /** When true, IGR MIS SRO counts ([1], [2], and SROs integrated with land records) may be decreased until the time below. */
    @Column(name = "igr_mis_allow_decrease", nullable = false, columnDefinition = "boolean default false")
    private boolean igrMisAllowDecrease = false;

    @Column(name = "igr_mis_decrease_allowed_until")
    private LocalDateTime igrMisDecreaseAllowedUntil;
}
