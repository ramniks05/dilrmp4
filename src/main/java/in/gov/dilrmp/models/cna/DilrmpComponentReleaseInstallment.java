package in.gov.dilrmp.models.cna;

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
@Table(name = "dilrmp_component_release_installment",
        uniqueConstraints = @UniqueConstraint(columnNames = {
                "dilrmp_phase", "state_id", "financial_year", "serial_no", "installment_no"
        }))
@Getter
@Setter
@NoArgsConstructor
public class DilrmpComponentReleaseInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dilrmp_phase", nullable = false)
    private String dilrmpPhase;

    @Column(name = "state_id", nullable = false)
    private Long stateId;

    @Column(name = "financial_year", nullable = false)
    private String financialYear;

    @Column(name = "serial_no", nullable = false)
    private Integer serialNo;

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
