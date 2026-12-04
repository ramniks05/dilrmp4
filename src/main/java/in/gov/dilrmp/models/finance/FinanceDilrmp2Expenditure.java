package in.gov.dilrmp.models.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "finance_dilrmp2_expenditure",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"state_id", "component_type_id", "serial_no"}),
                @UniqueConstraint(columnNames = {"state_id", "component_id"})
        })
@Getter
@Setter
@NoArgsConstructor
public class FinanceDilrmp2Expenditure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_id", nullable = false)
    private Long stateId;

    @Column(name = "state_name", nullable = false)
    private String stateName;

    @Column(name = "serial_no", nullable = false)
    private Integer serialNo;

    @Column(name = "component_type_id")
    private Long componentTypeId;

    @Column(name = "component_id")
    private Long componentId;

    @Column(name = "component_name", nullable = false, length = 500)
    private String componentName;

    @Column(name = "fund_sanctioned", precision = 15, scale = 2)
    private BigDecimal fundSanctioned;

    @Column(name = "amount_cancelled", precision = 15, scale = 2)
    private BigDecimal amountCancelled;

    @Column(name = "fund_released", precision = 15, scale = 2)
    private BigDecimal fundReleased;

    @Column(name = "updated_on")
    private LocalDateTime updatedOn;
}
