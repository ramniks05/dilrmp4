package in.gov.dilrmp.repositories.admin;

import in.gov.dilrmp.models.admin.MasterComponent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MasterComponentRepository extends JpaRepository<MasterComponent, Long> {

    List<MasterComponent> findByComponentTypeIdAndParentIsNullOrderByDisplayOrderAscIdAsc(Long componentTypeId);

    List<MasterComponent> findByParentIdOrderByDisplayOrderAscIdAsc(Long parentId);

    @Query("select coalesce(max(c.displayOrder), 0) from MasterComponent c where c.componentType.id = :typeId and c.parent is null")
    int findMaxRootOrder(@Param("typeId") Long typeId);

    @Query("select coalesce(max(c.displayOrder), 0) from MasterComponent c where c.parent.id = :parentId")
    int findMaxChildOrder(@Param("parentId") Long parentId);
}
