package in.gov.dilrmp.repositories.site;

import in.gov.dilrmp.models.site.HomeBanner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HomeBannerRepository extends JpaRepository<HomeBanner, Long> {
    List<HomeBanner> findByActiveTrueOrderBySortOrderAscIdAsc();
    List<HomeBanner> findAllByOrderBySortOrderAscIdAsc();
}
