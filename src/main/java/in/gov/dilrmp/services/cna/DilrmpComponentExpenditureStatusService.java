package in.gov.dilrmp.services.cna;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.cna.ComponentRowInput;
import in.gov.dilrmp.models.cna.DilrmpComponentExpenditureStatus;
import in.gov.dilrmp.models.cna.DilrmpComponentReleaseInstallment;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class DilrmpComponentExpenditureStatusService {

    public static final String DEFAULT_PHASE = "Phase 3.0";
    public static final String DEFAULT_FINANCIAL_YEAR = "2025-26";
    public static final String DEFAULT_STATE_NAME = "Assam";

    public static final List<String> DILRMP_PHASES = List.of("Phase 2.0", "Phase 3.0");

    public static final List<String> FINANCIAL_YEARS = List.of(
            "2019-20", "2020-21", "2021-22", "2022-23", "2023-24", "2024-25", "2025-26", "2026-27"
    );

    public static final List<String> COMPONENT_NAMES = List.of(
            "Digitization, Georefencing and assigning Unique Land Parcel Identification Number",
            "Modern Record Room (Tehsil)",
            "Consent-based integration of Aadhaar number, seeding of Mobile number and Address in Land Record database",
            "Computerization of Revenue Courts and their integration with Land Record",
            "Core GIS, Landstack Software Development",
            "NAKSHA Pilot – Urban Land Record",
            "Computerization of Registration Process",
            "Registration Repository",
            "Modernization of Sub Registrar Offices (SROs)",
            "Evaluation Studies, IEC and Training",
            "Programming Management Unit (PMU)"
    );

    private static final DateTimeFormatter INSTALLMENT_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    @Autowired
    private DilrmpComponentExpenditureStatusRepository repository;

    @Autowired
    private DilrmpComponentReleaseInstallmentRepository installmentRepository;

    @Autowired
    private StateService stateService;

    public List<State> getStates() {
        return stateService.findAllOrderByStateName();
    }

    public Optional<State> findDefaultState() {
        return stateService.findAllOrderByStateName().stream()
                .filter(state -> DEFAULT_STATE_NAME.equalsIgnoreCase(state.getName()))
                .findFirst();
    }

    public List<Map<String, Object>> getComponentRows(String dilrmpPhase, Long stateId, String financialYear) {
        State state = resolveState(stateId);
        List<DilrmpComponentExpenditureStatus> savedRows = repository
                .findByDilrmpPhaseAndStateIdAndFinancialYearOrderBySerialNoAsc(
                        dilrmpPhase, state.getId(), financialYear);

        Map<Integer, DilrmpComponentExpenditureStatus> savedBySerial = new LinkedHashMap<>();
        for (DilrmpComponentExpenditureStatus row : savedRows) {
            savedBySerial.put(row.getSerialNo(), row);
        }
        Map<Integer, List<DilrmpComponentReleaseInstallment>> installmentsBySerial =
                installmentsBySerial(dilrmpPhase, state.getId(), financialYear);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < COMPONENT_NAMES.size(); i++) {
            int serialNo = i + 1;
            DilrmpComponentExpenditureStatus saved = savedBySerial.get(serialNo);
            rows.add(toRowMap(serialNo, COMPONENT_NAMES.get(i), saved, installmentsBySerial.get(serialNo)));
        }
        return rows;
    }

    public Map<String, Object> installments(String dilrmpPhase, Long stateId, String financialYear, Integer serialNo) {
        State state = resolveScope(dilrmpPhase, stateId, financialYear, serialNo);
        return installmentPanel(state.getId(), serialNo, componentName(serialNo), installmentRepository
                .findByDilrmpPhaseAndStateIdAndFinancialYearAndSerialNoOrderByInstallmentNoAsc(
                        dilrmpPhase, state.getId(), financialYear, serialNo));
    }

    @Transactional
    public Map<String, Object> saveInstallment(String dilrmpPhase, Long stateId, String financialYear,
                                               Integer serialNo, LocalDate releaseDate,
                                               String fundReleased, String componentFundReleased) {
        if (releaseDate == null) {
            throw new IllegalArgumentException("Release Date is mandatory.");
        }
        BigDecimal amount = requireAmount(fundReleased);
        BigDecimal limit = componentFundLimit(componentFundReleased);
        State state = resolveScope(dilrmpPhase, stateId, financialYear, serialNo);
        List<DilrmpComponentReleaseInstallment> existing = installmentRepository
                .findByDilrmpPhaseAndStateIdAndFinancialYearAndSerialNoOrderByInstallmentNoAsc(
                        dilrmpPhase, state.getId(), financialYear, serialNo);
        requireInstallmentTotal(existing, null, amount, limit);
        int next = 1;
        for (DilrmpComponentReleaseInstallment saved : existing) {
            if (saved.getInstallmentNo() != null && saved.getInstallmentNo() >= next) {
                next = saved.getInstallmentNo() + 1;
            }
        }
        DilrmpComponentReleaseInstallment created = new DilrmpComponentReleaseInstallment();
        created.setDilrmpPhase(dilrmpPhase);
        created.setStateId(state.getId());
        created.setFinancialYear(financialYear);
        created.setSerialNo(serialNo);
        created.setComponentName(componentName(serialNo));
        created.setInstallmentNo(next);
        created.setInstallmentName(installmentName(next));
        created.setFundReleased(amount);
        created.setReleaseDate(releaseDate);
        created.setUpdatedOn(LocalDateTime.now());
        installmentRepository.save(created);
        existing.add(created);
        updateStoredBalance(dilrmpPhase, state.getId(), financialYear, serialNo, existing);
        return installmentPanel(state.getId(), serialNo, componentName(serialNo), existing);
    }

    @Transactional
    public Map<String, Object> updateInstallment(String dilrmpPhase, Long stateId, String financialYear,
                                                 Integer serialNo, Long installmentId, LocalDate releaseDate,
                                                 String fundReleased, String componentFundReleased) {
        if (releaseDate == null) {
            throw new IllegalArgumentException("Release Date is mandatory.");
        }
        BigDecimal amount = requireAmount(fundReleased);
        BigDecimal limit = componentFundLimit(componentFundReleased);
        State state = resolveScope(dilrmpPhase, stateId, financialYear, serialNo);
        List<DilrmpComponentReleaseInstallment> existing = installmentRepository
                .findByDilrmpPhaseAndStateIdAndFinancialYearAndSerialNoOrderByInstallmentNoAsc(
                        dilrmpPhase, state.getId(), financialYear, serialNo);
        requireInstallmentTotal(existing, installmentId, amount, limit);
        DilrmpComponentReleaseInstallment saved = requireInstallment(installmentId, dilrmpPhase, state.getId(), financialYear, serialNo);
        saved.setFundReleased(amount);
        saved.setReleaseDate(releaseDate);
        saved.setUpdatedOn(LocalDateTime.now());
        installmentRepository.save(saved);
        updateStoredBalance(dilrmpPhase, state.getId(), financialYear, serialNo, installmentRepository
                .findByDilrmpPhaseAndStateIdAndFinancialYearAndSerialNoOrderByInstallmentNoAsc(
                        dilrmpPhase, state.getId(), financialYear, serialNo));
        return installments(dilrmpPhase, stateId, financialYear, serialNo);
    }

    @Transactional
    public Map<String, Object> deleteInstallment(String dilrmpPhase, Long stateId, String financialYear,
                                                 Integer serialNo, Long installmentId) {
        State state = resolveScope(dilrmpPhase, stateId, financialYear, serialNo);
        DilrmpComponentReleaseInstallment saved = requireInstallment(installmentId, dilrmpPhase, state.getId(), financialYear, serialNo);
        installmentRepository.delete(saved);
        updateStoredBalance(dilrmpPhase, state.getId(), financialYear, serialNo, installmentRepository
                .findByDilrmpPhaseAndStateIdAndFinancialYearAndSerialNoOrderByInstallmentNoAsc(
                        dilrmpPhase, state.getId(), financialYear, serialNo));
        return installments(dilrmpPhase, stateId, financialYear, serialNo);
    }

    @Transactional
    public void saveComponentRows(String dilrmpPhase, Long stateId, String financialYear,
                                  List<ComponentRowInput> inputs) {
        State state = resolveState(stateId);
        repository.deleteByDilrmpPhaseAndStateIdAndFinancialYear(dilrmpPhase, state.getId(), financialYear);

        LocalDateTime now = LocalDateTime.now();
        Map<Integer, List<DilrmpComponentReleaseInstallment>> installments = installmentsBySerial(
                dilrmpPhase, state.getId(), financialYear);
        List<DilrmpComponentExpenditureStatus> entities = new ArrayList<>();
        for (int i = 0; i < COMPONENT_NAMES.size(); i++) {
            int serialNo = i + 1;
            ComponentRowInput input = findInput(inputs, serialNo);

            DilrmpComponentExpenditureStatus entity = new DilrmpComponentExpenditureStatus();
            entity.setDilrmpPhase(dilrmpPhase);
            entity.setStateId(state.getId());
            entity.setStateName(state.getName());
            entity.setFinancialYear(financialYear);
            entity.setSerialNo(serialNo);
            entity.setComponentName(COMPONENT_NAMES.get(i));
            entity.setSanctionIssued(parseAmount(input != null ? input.getSanctionIssued() : null));
            entity.setSanctionCancelled(parseAmount(input != null ? input.getSanctionCancelled() : null));
            BigDecimal releasedAmount = parseAmount(input != null ? input.getFundReleased() : null);
            BigDecimal installmentSum = installmentTotal(installments.get(serialNo));
            BigDecimal issuedAmount = entity.getSanctionIssued() == null ? BigDecimal.ZERO : entity.getSanctionIssued();
            BigDecimal cancelledAmount = entity.getSanctionCancelled() == null ? BigDecimal.ZERO : entity.getSanctionCancelled();
            BigDecimal revisedAmount = issuedAmount.subtract(cancelledAmount);
            BigDecimal releasedOrZero = releasedAmount == null ? BigDecimal.ZERO : releasedAmount;
            if (releasedOrZero.compareTo(revisedAmount) > 0) {
                throw new IllegalArgumentException("Fund Released cannot be greater than Revised Sanction (A-B) for "
                        + COMPONENT_NAMES.get(i) + ".");
            }
            if (releasedOrZero.compareTo(installmentSum) < 0) {
                throw new IllegalArgumentException("Fund Released cannot be less than the total Fund Released Installments for "
                        + COMPONENT_NAMES.get(i) + ".");
            }
            entity.setFundReleased(releasedAmount);
            entity.setFundReleasedDate(parseDate(input != null ? input.getFundReleasedDate() : null));
            entity.setFundBalance(releasedAmount == null ? null : releasedAmount.subtract(installmentSum));
            entity.setUpdatedOn(now);
            entities.add(entity);
        }
        repository.saveAll(entities);
    }

    private ComponentRowInput findInput(List<ComponentRowInput> inputs, int serialNo) {
        if (inputs == null) {
            return null;
        }
        return inputs.stream()
                .filter(input -> input.getSerialNo() != null && input.getSerialNo() == serialNo)
                .findFirst()
                .orElse(null);
    }

    private State resolveState(Long stateId) {
        if (stateId == null) {
            throw new IllegalArgumentException("Please select State / UT.");
        }
        return stateService.findAllOrderByStateName().stream()
                .filter(state -> state.getId().equals(stateId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid State / UT selected."));
    }

    private Map<String, Object> toRowMap(int serialNo, String componentName, DilrmpComponentExpenditureStatus saved,
                                         List<DilrmpComponentReleaseInstallment> installments) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("serialNo", serialNo);
        row.put("componentName", componentName);
        row.put("sanctionIssued", formatAmount(saved != null ? saved.getSanctionIssued() : null));
        row.put("sanctionCancelled", formatAmount(saved != null ? saved.getSanctionCancelled() : null));
        row.put("revisedSanction", formatAmount(computeRevisedSanction(saved)));
        BigDecimal released = saved != null ? saved.getFundReleased() : null;
        BigDecimal installmentSum = installmentTotal(installments);
        row.put("fundReleased", formatAmount(released));
        row.put("fundReleasedDate", saved != null && saved.getFundReleasedDate() != null
                ? saved.getFundReleasedDate().toString() : "");
        row.put("installmentTotal", formatAmount(installmentSum));
        row.put("fundBalance", released == null ? "" : formatAmount(released.subtract(installmentSum)));
        row.put("installments", toInstallmentItems(installments));
        return row;
    }

    private Map<Integer, List<DilrmpComponentReleaseInstallment>> installmentsBySerial(String dilrmpPhase, Long stateId,
                                                                                      String financialYear) {
        Map<Integer, List<DilrmpComponentReleaseInstallment>> grouped = new LinkedHashMap<>();
        for (DilrmpComponentReleaseInstallment item : installmentRepository
                .findByDilrmpPhaseAndStateIdAndFinancialYearOrderByInstallmentNoAsc(dilrmpPhase, stateId, financialYear)) {
            List<DilrmpComponentReleaseInstallment> list = grouped.get(item.getSerialNo());
            if (list == null) {
                list = new ArrayList<>();
                grouped.put(item.getSerialNo(), list);
            }
            list.add(item);
        }
        return grouped;
    }

    private Map<String, Object> installmentPanel(Long stateId, int serialNo, String componentName,
                                                 List<DilrmpComponentReleaseInstallment> saved) {
        Map<String, Object> panel = new LinkedHashMap<>();
        panel.put("stateId", stateId);
        panel.put("serialNo", serialNo);
        panel.put("componentName", componentName);
        List<Map<String, String>> items = toInstallmentItems(saved);
        int max = 0;
        if (saved != null) {
            for (DilrmpComponentReleaseInstallment item : saved) {
                if (item.getInstallmentNo() != null && item.getInstallmentNo() > max) {
                    max = item.getInstallmentNo();
                }
            }
        }
        panel.put("installments", items);
        panel.put("nextName", installmentName(max + 1));
        return panel;
    }

    private List<Map<String, String>> toInstallmentItems(List<DilrmpComponentReleaseInstallment> saved) {
        List<Map<String, String>> items = new ArrayList<>();
        if (saved == null) {
            return items;
        }
        for (DilrmpComponentReleaseInstallment item : saved) {
            Map<String, String> view = new LinkedHashMap<>();
            view.put("id", item.getId() == null ? "" : item.getId().toString());
            view.put("name", item.getInstallmentName());
            view.put("fundReleased", formatAmount(item.getFundReleased()));
            view.put("releaseDate", item.getReleaseDate() == null ? "" : item.getReleaseDate().format(INSTALLMENT_DATE));
            view.put("releaseDateIso", item.getReleaseDate() == null ? "" : item.getReleaseDate().toString());
            items.add(view);
        }
        return items;
    }

    private DilrmpComponentReleaseInstallment requireInstallment(Long installmentId, String dilrmpPhase, Long stateId,
                                                                String financialYear, Integer serialNo) {
        if (installmentId == null) {
            throw new IllegalArgumentException("Select an installment.");
        }
        DilrmpComponentReleaseInstallment saved = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment was not found."));
        if (!dilrmpPhase.equals(saved.getDilrmpPhase())
                || !stateId.equals(saved.getStateId())
                || !financialYear.equals(saved.getFinancialYear())
                || !serialNo.equals(saved.getSerialNo())) {
            throw new IllegalArgumentException("Installment was not found.");
        }
        return saved;
    }

    private BigDecimal componentFundLimit(String componentFundReleased) {
        BigDecimal limit = parseAmount(componentFundReleased);
        return limit == null ? BigDecimal.ZERO : limit;
    }

    private void requireInstallmentTotal(List<DilrmpComponentReleaseInstallment> existing, Long ignoreId,
                                         BigDecimal amount, BigDecimal limit) {
        BigDecimal total = amount == null ? BigDecimal.ZERO : amount;
        if (existing != null) {
            for (DilrmpComponentReleaseInstallment item : existing) {
                if (ignoreId != null && ignoreId.equals(item.getId())) {
                    continue;
                }
                if (item.getFundReleased() != null) {
                    total = total.add(item.getFundReleased());
                }
            }
        }
        if (limit == null) {
            limit = BigDecimal.ZERO;
        }
        if (total.compareTo(limit) > 0) {
            throw new IllegalArgumentException("Total Fund Released Installments cannot be greater than Fund Released.");
        }
    }

    private BigDecimal installmentTotal(List<DilrmpComponentReleaseInstallment> installments) {
        BigDecimal total = BigDecimal.ZERO;
        if (installments == null) {
            return total;
        }
        for (DilrmpComponentReleaseInstallment item : installments) {
            if (item.getFundReleased() != null) {
                total = total.add(item.getFundReleased());
            }
        }
        return total;
    }

    private void updateStoredBalance(String dilrmpPhase, Long stateId, String financialYear, int serialNo,
                                     List<DilrmpComponentReleaseInstallment> installments) {
        BigDecimal total = installmentTotal(installments);
        for (DilrmpComponentExpenditureStatus row : repository
                .findByDilrmpPhaseAndStateIdAndFinancialYearOrderBySerialNoAsc(dilrmpPhase, stateId, financialYear)) {
            if (row.getSerialNo() != null && row.getSerialNo() == serialNo) {
                BigDecimal released = row.getFundReleased() == null ? BigDecimal.ZERO : row.getFundReleased();
                row.setFundBalance(released.subtract(total));
                row.setUpdatedOn(LocalDateTime.now());
                repository.save(row);
                return;
            }
        }
    }

    private State resolveScope(String dilrmpPhase, Long stateId, String financialYear, Integer serialNo) {
        if (dilrmpPhase == null || !DILRMP_PHASES.contains(dilrmpPhase)) {
            throw new IllegalArgumentException("Select a DILRMP phase.");
        }
        if (financialYear == null || !FINANCIAL_YEARS.contains(financialYear)) {
            throw new IllegalArgumentException("Select a Financial Year.");
        }
        if (serialNo == null || serialNo < 1 || serialNo > COMPONENT_NAMES.size()) {
            throw new IllegalArgumentException("Select a component.");
        }
        return resolveState(stateId);
    }

    private String componentName(int serialNo) {
        return COMPONENT_NAMES.get(serialNo - 1);
    }

    private String installmentName(int number) {
        int tens = number % 100;
        String suffix = "th";
        if (tens < 11 || tens > 13) {
            int ones = number % 10;
            if (ones == 1) {
                suffix = "st";
            } else if (ones == 2) {
                suffix = "nd";
            } else if (ones == 3) {
                suffix = "rd";
            }
        }
        return number + suffix + " Installment";
    }

    private BigDecimal computeRevisedSanction(DilrmpComponentExpenditureStatus saved) {
        if (saved == null) {
            return null;
        }
        BigDecimal issued = safeAmount(saved.getSanctionIssued());
        BigDecimal cancelled = safeAmount(saved.getSanctionCancelled());
        return issued.subtract(cancelled);
    }

    private BigDecimal requireAmount(String value) {
        BigDecimal amount = parseAmount(value);
        if (amount == null) {
            throw new IllegalArgumentException("Fund Released is mandatory.");
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Fund Released must be a number.");
        }
        return amount;
    }

    private BigDecimal parseAmount(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Fund Released must be a number.");
        }
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return LocalDate.parse(value.trim());
    }

    private BigDecimal safeAmount(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private String formatAmount(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

}
