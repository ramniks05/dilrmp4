package in.gov.dilrmp.services.survey;

import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.survey.SurveySanctionRelease;
import in.gov.dilrmp.repositories.administrativeBoundry.DistrictRepositry;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import in.gov.dilrmp.repositories.survey.SurveySanctionReleaseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SurveySanctionReleaseService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final StateRepositry stateRepositry;
    private final DistrictRepositry districtRepositry;
    private final SurveySanctionReleaseRepository repository;

    public SurveySanctionReleaseService(StateRepositry stateRepositry,
                                        DistrictRepositry districtRepositry,
                                        SurveySanctionReleaseRepository repository) {
        this.stateRepositry = stateRepositry;
        this.districtRepositry = districtRepositry;
        this.repository = repository;
    }

    public List<State> states() {
        return stateRepositry.findAllOrderByStateName();
    }

    @Transactional(readOnly = true)
    public SurveySanctionForm load(Long stateId) {
        State state = requireState(stateId);
        Map<Long, SurveySanctionRelease> saved = new LinkedHashMap<>();
        for (SurveySanctionRelease row : repository.findByStateId(state.getId())) {
            saved.put(row.getDistrictId(), row);
        }
        List<District> districts = districtRepositry.findAllDistrictByStateID(state.getId());
        SurveySanctionForm form = new SurveySanctionForm();
        form.stateId = state.getId();
        form.stateName = state.getName();
        form.componentName = SurveySanctionRelease.COMPONENT_NAME;
        form.period = SurveySanctionRelease.PERIOD;
        List<SurveySanctionRow> rows = new ArrayList<>();
        int serial = 1;
        for (District district : districts) {
            SurveySanctionRelease existing = saved.get(district.getId());
            SurveySanctionRow row = new SurveySanctionRow();
            row.serialNo = serial++;
            row.districtId = district.getId();
            row.districtName = district.getName();
            row.componentName = SurveySanctionRelease.COMPONENT_NAME;
            row.fundSanctioned = moneyOrZero(existing == null ? null : existing.getFundSanctioned());
            row.areaSqKm = moneyOrZero(existing == null ? null : existing.getAreaSqKm());
            row.areaCancelled = moneyOrZero(existing == null ? null : existing.getAreaCancelled());
            row.revisedAreaSqKm = revised(row.areaSqKm, row.areaCancelled);
            row.amountCancelled = moneyOrZero(existing == null ? null : existing.getAmountCancelled());
            row.revisedSanctionedFund = revised(row.fundSanctioned, row.amountCancelled);
            row.saved = existing != null;
            rows.add(row);
            form.totalFundSanctioned = form.totalFundSanctioned.add(row.fundSanctioned);
            form.totalAreaSqKm = form.totalAreaSqKm.add(row.areaSqKm);
            form.totalAreaCancelled = form.totalAreaCancelled.add(row.areaCancelled);
            form.totalRevisedAreaSqKm = form.totalRevisedAreaSqKm.add(row.revisedAreaSqKm);
            form.totalAmountCancelled = form.totalAmountCancelled.add(row.amountCancelled);
            form.totalRevisedSanctionedFund = form.totalRevisedSanctionedFund.add(row.revisedSanctionedFund);
        }
        form.rows = rows;
        form.districtCount = rows.size();
        return form;
    }

    @Transactional
    public SurveySanctionRow save(Long stateId, Long districtId, String fundSanctioned, String areaSqKm,
                                  String areaCancelled, String amountCancelled) {
        State state = requireState(stateId);
        District district = districtRepositry.findById(districtId).orElse(null);
        if (district == null || district.getState() == null || !state.getId().equals(district.getState().getId())) {
            throw new IllegalArgumentException("Select a district of the chosen State/UT.");
        }
        BigDecimal sanctioned = money(fundSanctioned, "District Fund Sanctioned");
        BigDecimal area = money(areaSqKm, "Area (sq. km)");
        BigDecimal areaCut = money(areaCancelled, "Area (sq. km) Cancelled");
        BigDecimal cancelled = money(amountCancelled, "Amount Cancelled");
        if (cancelled.compareTo(sanctioned) > 0) {
            throw new IllegalArgumentException("Amount Cancelled cannot be greater than District Fund Sanctioned.");
        }
        if (areaCut.compareTo(area) > 0) {
            throw new IllegalArgumentException("Area (sq. km) Cancelled cannot be greater than Area (sq. km).");
        }
        BigDecimal revised = revised(sanctioned, cancelled);
        BigDecimal revisedArea = revised(area, areaCut);
        SurveySanctionRelease row = repository.findByStateIdAndDistrictId(state.getId(), district.getId())
                .orElseGet(SurveySanctionRelease::new);
        row.setStateId(state.getId());
        row.setStateName(state.getName());
        row.setDistrictId(district.getId());
        row.setDistrictName(district.getName());
        row.setComponentName(SurveySanctionRelease.COMPONENT_NAME);
        row.setFundSanctioned(sanctioned);
        row.setAreaSqKm(area);
        row.setAreaCancelled(areaCut);
        row.setAmountCancelled(cancelled);
        if (row.getFundReleased() == null) {
            row.setFundReleased(ZERO);
        }
        row.setUpdatedOn(LocalDateTime.now());
        repository.save(row);

        SurveySanctionRow saved = new SurveySanctionRow();
        saved.districtId = district.getId();
        saved.districtName = district.getName();
        saved.componentName = SurveySanctionRelease.COMPONENT_NAME;
        saved.fundSanctioned = sanctioned;
        saved.areaSqKm = area;
        saved.areaCancelled = areaCut;
        saved.revisedAreaSqKm = revisedArea;
        saved.amountCancelled = cancelled;
        saved.revisedSanctionedFund = revised;
        saved.saved = true;
        return saved;
    }

    private State requireState(Long stateId) {
        if (stateId == null) {
            throw new IllegalArgumentException("Select a State/UT.");
        }
        return stateRepositry.findById(stateId)
                .orElseThrow(() -> new IllegalArgumentException("Select a State/UT."));
    }

    private static BigDecimal money(String raw, String label) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) {
            return ZERO;
        }
        if (!text.matches("\\d+(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException(label + " must be a number with up to 2 decimal places.");
        }
        return new BigDecimal(text).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal moneyOrZero(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal revised(BigDecimal sanctioned, BigDecimal cancelled) {
        BigDecimal value = sanctioned.subtract(cancelled);
        return value.signum() < 0 ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static class SurveySanctionForm {
        private Long stateId;
        private String stateName;
        private String componentName;
        private String period;
        private List<SurveySanctionRow> rows = new ArrayList<>();
        private int districtCount;
        private BigDecimal totalFundSanctioned = ZERO;
        private BigDecimal totalAreaSqKm = ZERO;
        private BigDecimal totalAreaCancelled = ZERO;
        private BigDecimal totalRevisedAreaSqKm = ZERO;
        private BigDecimal totalAmountCancelled = ZERO;
        private BigDecimal totalRevisedSanctionedFund = ZERO;

        public Long getStateId() { return stateId; }
        public String getStateName() { return stateName; }
        public String getComponentName() { return componentName; }
        public String getPeriod() { return period; }
        public List<SurveySanctionRow> getRows() { return rows; }
        public int getDistrictCount() { return districtCount; }
        public BigDecimal getTotalFundSanctioned() { return totalFundSanctioned; }
        public BigDecimal getTotalAreaSqKm() { return totalAreaSqKm; }
        public BigDecimal getTotalAreaCancelled() { return totalAreaCancelled; }
        public BigDecimal getTotalRevisedAreaSqKm() { return totalRevisedAreaSqKm; }
        public BigDecimal getTotalAmountCancelled() { return totalAmountCancelled; }
        public BigDecimal getTotalRevisedSanctionedFund() { return totalRevisedSanctionedFund; }
    }

    public static class SurveySanctionRow {
        private int serialNo;
        private Long districtId;
        private String districtName;
        private String componentName;
        private BigDecimal fundSanctioned;
        private BigDecimal areaSqKm;
        private BigDecimal areaCancelled;
        private BigDecimal revisedAreaSqKm;
        private BigDecimal amountCancelled;
        private BigDecimal revisedSanctionedFund;
        private boolean saved;

        public int getSerialNo() { return serialNo; }
        public Long getDistrictId() { return districtId; }
        public String getDistrictName() { return districtName; }
        public String getComponentName() { return componentName; }
        public BigDecimal getFundSanctioned() { return fundSanctioned; }
        public BigDecimal getAreaSqKm() { return areaSqKm; }
        public BigDecimal getAreaCancelled() { return areaCancelled; }
        public BigDecimal getRevisedAreaSqKm() { return revisedAreaSqKm; }
        public BigDecimal getAmountCancelled() { return amountCancelled; }
        public BigDecimal getRevisedSanctionedFund() { return revisedSanctionedFund; }
        public boolean isSaved() { return saved; }
    }
}
