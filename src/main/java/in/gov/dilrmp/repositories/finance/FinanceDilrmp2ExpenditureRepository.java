package in.gov.dilrmp.repositories.finance;

import in.gov.dilrmp.models.finance.FinanceDilrmp2Expenditure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FinanceDilrmp2ExpenditureRepository extends JpaRepository<FinanceDilrmp2Expenditure, Long> {

    List<FinanceDilrmp2Expenditure> findByStateIdOrderBySerialNoAsc(Long stateId);
}
