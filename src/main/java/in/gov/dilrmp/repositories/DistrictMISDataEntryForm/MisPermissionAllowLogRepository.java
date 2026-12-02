package in.gov.dilrmp.repositories.DistrictMISDataEntryForm;

import in.gov.dilrmp.models.dataEntryModel.MisPermissionAllowLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MisPermissionAllowLogRepository extends JpaRepository<MisPermissionAllowLog, Long> {

    List<MisPermissionAllowLog> findByState_IdOrderByAllowedOnDesc(Long stateId);
}
