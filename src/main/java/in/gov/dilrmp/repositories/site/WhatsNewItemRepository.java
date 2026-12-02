package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.WhatsNewItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WhatsNewItemRepository extends JpaRepository<WhatsNewItem, Long> {
    List<WhatsNewItem> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<WhatsNewItem> findAllByOrderBySortOrderAscIdAsc();
}
