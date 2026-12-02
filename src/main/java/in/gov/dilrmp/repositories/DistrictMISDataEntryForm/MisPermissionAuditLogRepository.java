package in.gov.dilrmp.repositories.DistrictMISDataEntryForm;

import in.gov.dilrmp.models.dataEntryModel.MisPermissionAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface MisPermissionAuditLogRepository extends JpaRepository<MisPermissionAuditLog, Long> {

    @Query("SELECT l FROM MisPermissionAuditLog l "
            + "WHERE (:stateId < 0 OR l.stateId = :stateId) "
            + "AND l.modifiedOn >= :fromOn "
            + "AND l.modifiedOn < :toOn "
            + "AND (:q = '' "
            + "OR LOWER(l.stateName) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(COALESCE(l.districtName, '')) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(COALESCE(l.username, '')) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(l.permissionType) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(l.previousStatus) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(l.newStatus) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(l.action) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "OR LOWER(l.modifiedBy) LIKE LOWER(CONCAT('%', :q, '%'))) "
            + "ORDER BY l.modifiedOn DESC, l.id DESC")
    List<MisPermissionAuditLog> search(
            @Param("stateId") Long stateId,
            @Param("q") String q,
            @Param("fromOn") LocalDateTime fromOn,
            @Param("toOn") LocalDateTime toOn);
}
