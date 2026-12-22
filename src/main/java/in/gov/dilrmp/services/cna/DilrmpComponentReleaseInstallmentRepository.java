package in.gov.dilrmp.services.cna;

import in.gov.dilrmp.models.cna.DilrmpComponentReleaseInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DilrmpComponentReleaseInstallmentRepository extends JpaRepository<DilrmpComponentReleaseInstallment, Long> {

    List<DilrmpComponentReleaseInstallment> findByDilrmpPhaseAndStateIdAndFinancialYearOrderByInstallmentNoAsc(
            String dilrmpPhase, Long stateId, String financialYear);

    List<DilrmpComponentReleaseInstallment> findByDilrmpPhaseAndStateIdAndFinancialYearAndSerialNoOrderByInstallmentNoAsc(
            String dilrmpPhase, Long stateId, String financialYear, Integer serialNo);
}
