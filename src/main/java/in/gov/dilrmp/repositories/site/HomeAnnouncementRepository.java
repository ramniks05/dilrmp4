package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.HomeAnnouncement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HomeAnnouncementRepository extends JpaRepository<HomeAnnouncement, Long> {
    List<HomeAnnouncement> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<HomeAnnouncement> findAllByOrderBySortOrderAscIdAsc();
}
