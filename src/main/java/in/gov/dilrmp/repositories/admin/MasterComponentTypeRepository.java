package in.gov.dilrmp.repositories.admin;

import in.gov.dilrmp.models.admin.MasterComponentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MasterComponentTypeRepository extends JpaRepository<MasterComponentType, Long> {

    List<MasterComponentType> findAllByOrderByTypeNameAsc();

    Optional<MasterComponentType> findByTypeNameIgnoreCase(String typeName);
}
