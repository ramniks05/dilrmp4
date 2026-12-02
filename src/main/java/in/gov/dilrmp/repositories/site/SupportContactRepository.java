package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.SupportContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportContactRepository extends JpaRepository<SupportContact, Long> {
    List<SupportContact> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<SupportContact> findAllByOrderBySortOrderAscIdAsc();
}
