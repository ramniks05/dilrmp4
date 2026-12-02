package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.OfficeAddress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfficeAddressRepository extends JpaRepository<OfficeAddress, Long> {
    List<OfficeAddress> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<OfficeAddress> findAllByOrderBySortOrderAscIdAsc();
}
