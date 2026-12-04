package in.gov.dilrmp.repositories.oomf;
import in.gov.dilrmp.models.oomf.OOMFReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface OOMFReportRepository extends JpaRepository<OOMFReport, Long> {

    List<OOMFReport> findByFinancialYearAndQuarter(String financialYear, String quarter);

    List<OOMFReport> findByFinancialYear(String financialYear);

    @Query("SELECT DISTINCT o.financialYear FROM OOMFReport o")
    List<String> findDistinctFinancialYears();

    @Query("SELECT DISTINCT o.quarter FROM OOMFReport o")
    List<String> findDistinctQuarters();


}
