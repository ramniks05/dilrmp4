package in.gov.dilrmp.repositories.DistrictMISDataEntryForm;

import in.gov.dilrmp.models.dataEntryModel.StateIgrMisDataEntryPermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StateIgrMisDataEntryPermissionRepository extends JpaRepository<StateIgrMisDataEntryPermission, Long> {

    Optional<StateIgrMisDataEntryPermission> findByState_Id(Long stateId);

    List<StateIgrMisDataEntryPermission> findByStateMisAllowDecreaseTrueAndStateMisDecreaseAllowedUntilBefore(LocalDateTime dateTime);

    List<StateIgrMisDataEntryPermission> findByIgrMisAllowDecreaseTrueAndIgrMisDecreaseAllowedUntilBefore(LocalDateTime dateTime);
}
