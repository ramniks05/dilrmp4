package in.gov.dilrmp.repositories.survey;

import in.gov.dilrmp.models.survey.SurveySanctionRelease;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SurveySanctionReleaseRepository extends JpaRepository<SurveySanctionRelease, Long> {

    List<SurveySanctionRelease> findByStateId(Long stateId);

    Optional<SurveySanctionRelease> findByStateIdAndDistrictId(Long stateId, Long districtId);
}
