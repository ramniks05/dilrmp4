package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.MinistryLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MinistryLinkRepository extends JpaRepository<MinistryLink, Long> {
    List<MinistryLink> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<MinistryLink> findAllByOrderBySortOrderAscIdAsc();
}
