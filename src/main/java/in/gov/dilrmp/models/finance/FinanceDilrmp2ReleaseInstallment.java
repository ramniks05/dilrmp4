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
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "finance_dilrmp2_release_installment",
        uniqueConstraints = @UniqueConstraint(columnNames = {"state_id", "component_id", "installment_no"}))
@Getter
@Setter
@NoArgsConstructor
public class FinanceDilrmp2ReleaseInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_id", nullable = false)
    private Long stateId;

    @Column(name = "component_id", nullable = false)
    private Long componentId;

    @Column(name = "component_name", nullable = false, length = 500)
    private String componentName;

    @Column(name = "installment_no", nullable = false)
    private Integer installmentNo;

    @Column(name = "installment_name", nullable = false, length = 40)
    private String installmentName;

    @Column(name = "fund_released", precision = 15, scale = 2)
    private BigDecimal fundReleased;

    @Column(name = "release_date", nullable = false)
    private LocalDate releaseDate;

    @Column(name = "updated_on")
    private LocalDateTime updatedOn;
}
