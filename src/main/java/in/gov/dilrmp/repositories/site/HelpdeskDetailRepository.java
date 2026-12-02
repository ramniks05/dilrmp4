package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.HelpdeskDetail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HelpdeskDetailRepository extends JpaRepository<HelpdeskDetail, Long> {
    List<HelpdeskDetail> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<HelpdeskDetail> findAllByOrderBySortOrderAscIdAsc();
}
