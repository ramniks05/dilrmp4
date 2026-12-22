package in.gov.dilrmp.repositories.finance;

import in.gov.dilrmp.models.finance.FinanceDilrmp2ReleaseInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FinanceDilrmp2ReleaseInstallmentRepository extends JpaRepository<FinanceDilrmp2ReleaseInstallment, Long> {

    List<FinanceDilrmp2ReleaseInstallment> findByStateIdOrderByInstallmentNoAsc(Long stateId);

    List<FinanceDilrmp2ReleaseInstallment> findByStateIdAndComponentIdOrderByInstallmentNoAsc(Long stateId, Long componentId);
}
