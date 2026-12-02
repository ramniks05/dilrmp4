package in.gov.dilrmp.models.dataEntryModel;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StateIgrMisPermissionView {
    private Long stateId;
    private String stateName;
    private boolean stateMisAllowDecrease;
    private boolean igrMisAllowDecrease;
    private String stateMisPermissionLabel;
    private String igrMisPermissionLabel;
}
