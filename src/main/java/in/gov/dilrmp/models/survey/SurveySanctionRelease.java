package in.gov.dilrmp.models.survey;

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
@Table(name = "survey_sanction_release",
        uniqueConstraints = @UniqueConstraint(name = "uk_survey_sanction_state_district", columnNames = {"state_id", "district_id"}))
@Getter
@Setter
@NoArgsConstructor
public class SurveySanctionRelease {

    public static final String COMPONENT_NAME = "Survey/Resurvey";
    public static final String PERIOD = "2026-27 to 2030-31";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "state_id", nullable = false)
    private Long stateId;

    @Column(name = "state_name", nullable = false)
    private String stateName;

    @Column(name = "district_id", nullable = false)
    private Long districtId;

    @Column(name = "district_name", nullable = false)
    private String districtName;

    @Column(name = "component_name", nullable = false, length = 100)
    private String componentName;

    @Column(name = "fund_sanctioned", precision = 15, scale = 2)
    private BigDecimal fundSanctioned;

    @Column(name = "area_sq_km", precision = 15, scale = 2)
    private BigDecimal areaSqKm;

    @Column(name = "area_cancelled", precision = 15, scale = 2)
    private BigDecimal areaCancelled;

    @Column(name = "amount_cancelled", precision = 15, scale = 2)
    private BigDecimal amountCancelled;

    @Column(name = "fund_released", precision = 15, scale = 2)
    private BigDecimal fundReleased;

    @Column(name = "updated_on")
    private LocalDateTime updatedOn;
}
