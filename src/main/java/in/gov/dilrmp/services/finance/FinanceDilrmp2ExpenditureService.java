package in.gov.dilrmp.services.finance;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.admin.MasterComponentType;
import in.gov.dilrmp.models.finance.FinanceDilrmp2Expenditure;
import in.gov.dilrmp.models.finance.FinanceDilrmp2ReleaseInstallment;
import in.gov.dilrmp.repositories.finance.FinanceDilrmp2ExpenditureRepository;
import in.gov.dilrmp.repositories.finance.FinanceDilrmp2ReleaseInstallmentRepository;
import in.gov.dilrmp.services.adminService.MasterComponentService;
import in.gov.dilrmp.services.adminService.MasterComponentService.ComponentNode;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class FinanceDilrmp2ExpenditureService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private static final String FINANCE_EXPENDITURE_TYPE = "finance expenditure";
    private static final DateTimeFormatter INSTALLMENT_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final FinanceDilrmp2ExpenditureRepository repository;
    private final FinanceDilrmp2ReleaseInstallmentRepository installmentRepository;
    private final MasterComponentService componentService;
    private final StateService stateService;
    private final EntityManager entityManager;

    public FinanceDilrmp2ExpenditureService(FinanceDilrmp2ExpenditureRepository repository,
                                            FinanceDilrmp2ReleaseInstallmentRepository installmentRepository,
                                            MasterComponentService componentService,
                                            StateService stateService,
                                            EntityManager entityManager) {
        this.repository = repository;
        this.installmentRepository = installmentRepository;
        this.componentService = componentService;
        this.stateService = stateService;
        this.entityManager = entityManager;
    }

    public List<State> getStates() {
        return stateService.findAllOrderByStateName();
    }

    public List<MasterComponentType> getComponentTypes() {
        List<MasterComponentType> types = new ArrayList<>();
        for (MasterComponentType type : componentService.listTypes()) {
            if (isFinanceExpenditureType(type.getTypeName())) {
                types.add(type);
            }
        }
        return types;
    }

    public FinanceDilrmp2Form load(Long typeId, Long stateId) {
        MasterComponentType type = financeExpenditureType(typeId);
        State state = resolveState(stateId);
        List<ComponentNode> components = componentService.tree(type.getId());
        Map<Long, FinanceDilrmp2Expenditure> savedByComponent = new LinkedHashMap<>();
        Map<String, FinanceDilrmp2Expenditure> savedByName = new LinkedHashMap<>();
        indexSaved(repository.findByStateIdOrderBySerialNoAsc(state.getId()), type.getId(), savedByComponent, savedByName);
        Map<Long, List<FinanceDilrmp2ReleaseInstallment>> installmentsByComponent = installmentsByComponent(state.getId());

        FinanceDilrmp2Form form = new FinanceDilrmp2Form();
        form.setTypeId(type.getId());
        form.setTypeName(type.getTypeName());
        form.setStateId(state.getId());
        form.setStateName(state.getName());

        List<FinanceDilrmp2Form.Row> rows = new ArrayList<>();
        boolean saved = false;
        for (int i = 0; i < components.size(); i++) {
            ComponentNode component = components.get(i);
            FinanceDilrmp2Expenditure match = takeMatch(component, savedByComponent, savedByName);
            if (match != null) {
                saved = true;
            }
            rows.add(toRow(i + 1, component.getSerialLabel(), component, match,
                    installmentsByComponent.get(component.getId())));
        }
        form.setSaved(saved);
        form.setRows(rows);
        return form;
    }

    @Transactional
    public void save(Long typeId, Long stateId, List<Map<String, Object>> inputs) {
        MasterComponentType type = financeExpenditureType(typeId);
        State state = resolveState(stateId);
        List<ComponentNode> components = componentService.tree(type.getId());
        if (components.isEmpty()) {
            throw new IllegalArgumentException("Add components under Component Type \""
                    + type.getTypeName() + "\" in Master Components before saving.");
        }
        Map<Long, FinanceDilrmp2Expenditure> savedByComponent = new LinkedHashMap<>();
        Map<String, FinanceDilrmp2Expenditure> savedByName = new LinkedHashMap<>();
        List<FinanceDilrmp2Expenditure> existing = repository.findByStateIdOrderBySerialNoAsc(state.getId());
        indexSaved(existing, type.getId(), savedByComponent, savedByName);

        LocalDateTime now = LocalDateTime.now();
        List<FinanceDilrmp2Expenditure> toSave = new ArrayList<>();
        for (int i = 0; i < components.size(); i++) {
            ComponentNode component = components.get(i);
            String serialLabel = component.getSerialLabel();
            String componentName = component.getName();
            Map<String, Object> input = findInput(inputs, component.getId());
            BigDecimal sanctioned = parseAmount(input, "fundSanctioned", "Fund Sanctioned", serialLabel, componentName);
            BigDecimal cancelled = parseAmount(input, "amountCancelled", "Amount Cancelled", serialLabel, componentName);
            BigDecimal released = parseAmount(input, "fundReleased", "Fund Released", serialLabel, componentName);
            if (cancelled.compareTo(sanctioned) > 0) {
                throw new IllegalArgumentException("Amount Cancelled cannot exceed Fund Sanctioned for S. No. "
                        + serialLabel + " (" + componentName + ").");
            }
            requireReleasedWithinRevised(released, sanctioned, cancelled);

            FinanceDilrmp2Expenditure entity = takeMatch(component, savedByComponent, savedByName);
            if (entity == null) {
                entity = new FinanceDilrmp2Expenditure();
                entity.setStateId(state.getId());
            }
            entity.setStateName(state.getName());
            entity.setComponentTypeId(type.getId());
            entity.setComponentId(component.getId());
            entity.setComponentName(componentName);
            entity.setFundSanctioned(blankToNull(sanctioned));
            entity.setAmountCancelled(blankToNull(cancelled));
            entity.setFundReleased(blankToNull(released));
            entity.setUpdatedOn(now);
            entity.setSerialNo(-100000 - i);
            toSave.add(entity);
        }
        repository.saveAll(toSave);
        entityManager.flush();
        List<FinanceDilrmp2Expenditure> leftovers = new ArrayList<>();
        leftovers.addAll(savedByComponent.values());
        for (FinanceDilrmp2Expenditure named : savedByName.values()) {
            if (!leftovers.contains(named)) {
                leftovers.add(named);
            }
        }
        if (!leftovers.isEmpty()) {
            repository.deleteAll(leftovers);
            entityManager.flush();
        }
        for (int i = 0; i < toSave.size(); i++) {
            toSave.get(i).setSerialNo(i + 1);
        }
        repository.saveAll(toSave);
    }

    private void indexSaved(List<FinanceDilrmp2Expenditure> savedRows,
                            Long typeId,
                            Map<Long, FinanceDilrmp2Expenditure> savedByComponent,
                            Map<String, FinanceDilrmp2Expenditure> savedByName) {
        for (FinanceDilrmp2Expenditure saved : savedRows) {
            if (saved.getComponentTypeId() != null && !saved.getComponentTypeId().equals(typeId)) {
                continue;
            }
            if (saved.getComponentId() != null) {
                savedByComponent.put(saved.getComponentId(), saved);
            }
            savedByName.put(normalize(saved.getComponentName()), saved);
        }
    }

    private FinanceDilrmp2Expenditure takeMatch(ComponentNode component,
                                                Map<Long, FinanceDilrmp2Expenditure> savedByComponent,
                                                Map<String, FinanceDilrmp2Expenditure> savedByName) {
        FinanceDilrmp2Expenditure byId = savedByComponent.remove(component.getId());
        if (byId != null) {
            savedByName.remove(normalize(byId.getComponentName()));
            return byId;
        }
        FinanceDilrmp2Expenditure byName = savedByName.remove(normalize(component.getName()));
        if (byName == null) {
            return null;
        }
        if (byName.getComponentId() != null && !byName.getComponentId().equals(component.getId())) {
            savedByName.put(normalize(byName.getComponentName()), byName);
            return null;
        }
        savedByComponent.remove(byName.getComponentId());
        return byName;
    }

    public MasterComponentType financeExpenditureType(Long typeId) {
        MasterComponentType type = componentService.requireType(typeId);
        if (!isFinanceExpenditureType(type.getTypeName())) {
            throw new IllegalArgumentException("Select a Sanction and Release component type.");
        }
        return type;
    }

    private boolean isFinanceExpenditureType(String name) {
        return normalize(name).contains(FINANCE_EXPENDITURE_TYPE);
    }

    private String normalize(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ENGLISH);
    }

    public Map<String, Object> installments(Long typeId, Long stateId, Long componentId) {
        ComponentNode component = requireComponent(typeId, stateId, componentId);
        return installmentPanel(component, installmentRepository
                .findByStateIdAndComponentIdOrderByInstallmentNoAsc(stateId, componentId));
    }

    @Transactional
    public Map<String, Object> saveInstallment(Long typeId, Long stateId, Long componentId, Long installmentId,
                                               LocalDate releaseDate, String fundReleased, String componentFundReleased) {
        if (releaseDate == null) {
            throw new IllegalArgumentException("Release Date is mandatory.");
        }
        ComponentNode component = requireComponent(typeId, stateId, componentId);
        BigDecimal amount = requireAmount(fundReleased);
        BigDecimal limit = parseAmount(componentFundReleased);
        List<FinanceDilrmp2ReleaseInstallment> existing = installmentRepository
                .findByStateIdAndComponentIdOrderByInstallmentNoAsc(stateId, componentId);
        requireInstallmentTotal(existing, installmentId, amount, limit);
        FinanceDilrmp2ReleaseInstallment saved;
        if (installmentId == null) {
            int next = 1;
            for (FinanceDilrmp2ReleaseInstallment item : existing) {
                if (item.getInstallmentNo() != null && item.getInstallmentNo() >= next) {
                    next = item.getInstallmentNo() + 1;
                }
            }
            saved = new FinanceDilrmp2ReleaseInstallment();
            saved.setStateId(stateId);
            saved.setComponentId(component.getId());
            saved.setComponentName(component.getName());
            saved.setInstallmentNo(next);
            saved.setInstallmentName(installmentName(next));
            existing.add(saved);
        } else {
            saved = requireInstallment(installmentId, stateId, componentId);
        }
        saved.setFundReleased(amount);
        saved.setReleaseDate(releaseDate);
        saved.setUpdatedOn(LocalDateTime.now());
        installmentRepository.save(saved);
        List<FinanceDilrmp2ReleaseInstallment> savedInstallments = installmentRepository
                .findByStateIdAndComponentIdOrderByInstallmentNoAsc(stateId, componentId);
        syncFundReleased(stateId, componentId, savedInstallments);
        return installmentPanel(component, savedInstallments);
    }

    @Transactional
    public Map<String, Object> deleteInstallment(Long typeId, Long stateId, Long componentId, Long installmentId) {
        ComponentNode component = requireComponent(typeId, stateId, componentId);
        FinanceDilrmp2ReleaseInstallment saved = requireInstallment(installmentId, stateId, componentId);
        installmentRepository.delete(saved);
        List<FinanceDilrmp2ReleaseInstallment> savedInstallments = installmentRepository
                .findByStateIdAndComponentIdOrderByInstallmentNoAsc(stateId, componentId);
        syncFundReleased(stateId, componentId, savedInstallments);
        return installmentPanel(component, savedInstallments);
    }

    private void syncFundReleased(Long stateId, Long componentId, List<FinanceDilrmp2ReleaseInstallment> installments) {
        BigDecimal total = installmentTotal(installments);
        for (FinanceDilrmp2Expenditure row : repository.findByStateIdOrderBySerialNoAsc(stateId)) {
            if (componentId != null && componentId.equals(row.getComponentId())) {
                row.setFundReleased(blankToNull(total));
                row.setUpdatedOn(LocalDateTime.now());
                repository.save(row);
                return;
            }
        }
    }

    private FinanceDilrmp2Form.Row toRow(int serialNo, String serialLabel, ComponentNode component,
                                         FinanceDilrmp2Expenditure saved, List<FinanceDilrmp2ReleaseInstallment> installments) {
        FinanceDilrmp2Form.Row row = new FinanceDilrmp2Form.Row();
        row.setSerialNo(serialNo);
        row.setSerialLabel(serialLabel);
        row.setComponentId(component.getId());
        row.setComponentName(component.getName());
        row.setDepth(component.getDepth());
        BigDecimal sanctioned = saved != null ? saved.getFundSanctioned() : null;
        BigDecimal cancelled = saved != null ? saved.getAmountCancelled() : null;
        row.setFundSanctioned(formatAmount(sanctioned));
        row.setAmountCancelled(formatAmount(cancelled));
        BigDecimal revisedAmount = revised(sanctioned, cancelled);
        row.setRevisedSanctionedFund(formatAmount(revisedAmount));
        BigDecimal releasedAmount = saved != null ? saved.getFundReleased() : null;
        BigDecimal installmentSum = installmentTotal(installments);
        row.setFundReleased(formatAmount(releasedAmount));
        row.setInstallmentTotal(formatAmount(installmentSum));
        BigDecimal revisedOrZero = revisedAmount == null ? BigDecimal.ZERO : revisedAmount;
        row.setFundBalance(formatAmount(revisedOrZero.subtract(installmentSum)));
        row.setSaved(saved != null);
        return row;
    }

    @Transactional
    public void saveComponent(Long typeId, Long stateId, Long componentId,
                              String fundSanctioned, String amountCancelled, String fundReleased) {
        MasterComponentType type = financeExpenditureType(typeId);
        State state = resolveState(stateId);
        List<ComponentNode> components = componentService.tree(type.getId());
        ComponentNode component = null;
        int index = -1;
        for (int i = 0; i < components.size(); i++) {
            if (componentId != null && componentId.equals(components.get(i).getId())) {
                component = components.get(i);
                index = i;
                break;
            }
        }
        if (component == null) {
            throw new IllegalArgumentException("Select a component from this Component Type.");
        }
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("fundSanctioned", fundSanctioned);
        input.put("amountCancelled", amountCancelled);
        input.put("fundReleased", fundReleased);
        String serialLabel = component.getSerialLabel();
        String componentName = component.getName();
        BigDecimal sanctioned = parseAmount(input, "fundSanctioned", "Fund Sanctioned", serialLabel, componentName);
        BigDecimal cancelled = parseAmount(input, "amountCancelled", "Amount Cancelled", serialLabel, componentName);
        BigDecimal released = parseAmount(input, "fundReleased", "Fund Released", serialLabel, componentName);
        if (cancelled.compareTo(sanctioned) > 0) {
            throw new IllegalArgumentException("Amount Cancelled cannot exceed Fund Sanctioned for S. No. "
                    + serialLabel + " (" + componentName + ").");
        }
        requireReleasedWithinRevised(released, sanctioned, cancelled);
        BigDecimal installmentSum = installmentTotal(installmentRepository
                .findByStateIdAndComponentIdOrderByInstallmentNoAsc(state.getId(), componentId));
        if (released.compareTo(installmentSum) < 0) {
            throw new IllegalArgumentException("Fund Released cannot be less than the total Released Installments for S. No. "
                    + serialLabel + " (" + componentName + ").");
        }

        List<FinanceDilrmp2Expenditure> existing = repository.findByStateIdOrderBySerialNoAsc(state.getId());
        FinanceDilrmp2Expenditure entity = null;
        int maxSerial = 0;
        int desired = index + 1;
        boolean serialTaken = false;
        for (FinanceDilrmp2Expenditure row : existing) {
            if (row.getComponentTypeId() != null && !row.getComponentTypeId().equals(type.getId())) {
                continue;
            }
            if (row.getSerialNo() != null && row.getSerialNo() > maxSerial) {
                maxSerial = row.getSerialNo();
            }
            if (componentId.equals(row.getComponentId())) {
                entity = row;
            } else if (row.getSerialNo() != null && row.getSerialNo() == desired) {
                serialTaken = true;
            }
        }
        if (entity == null) {
            entity = new FinanceDilrmp2Expenditure();
            entity.setStateId(state.getId());
            entity.setSerialNo(serialTaken ? maxSerial + 1 : desired);
        }
        entity.setStateName(state.getName());
        entity.setComponentTypeId(type.getId());
        entity.setComponentId(component.getId());
        entity.setComponentName(componentName);
        entity.setFundSanctioned(blankToNull(sanctioned));
        entity.setAmountCancelled(blankToNull(cancelled));
        entity.setFundReleased(blankToNull(released));
        entity.setUpdatedOn(LocalDateTime.now());
        repository.save(entity);
    }

    private ComponentNode requireComponent(Long typeId, Long stateId, Long componentId) {
        MasterComponentType type = financeExpenditureType(typeId);
        resolveState(stateId);
        if (componentId == null) {
            throw new IllegalArgumentException("Select a component.");
        }
        for (ComponentNode component : componentService.tree(type.getId())) {
            if (componentId.equals(component.getId())) {
                return component;
            }
        }
        throw new IllegalArgumentException("Select a component from this Component Type.");
    }

    private FinanceDilrmp2ReleaseInstallment requireInstallment(Long installmentId, Long stateId, Long componentId) {
        if (installmentId == null) {
            throw new IllegalArgumentException("Select an installment.");
        }
        FinanceDilrmp2ReleaseInstallment saved = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new IllegalArgumentException("Installment was not found."));
        if (!stateId.equals(saved.getStateId()) || !componentId.equals(saved.getComponentId())) {
            throw new IllegalArgumentException("Installment was not found.");
        }
        return saved;
    }

    private Map<Long, List<FinanceDilrmp2ReleaseInstallment>> installmentsByComponent(Long stateId) {
        Map<Long, List<FinanceDilrmp2ReleaseInstallment>> grouped = new LinkedHashMap<>();
        for (FinanceDilrmp2ReleaseInstallment item : installmentRepository.findByStateIdOrderByInstallmentNoAsc(stateId)) {
            List<FinanceDilrmp2ReleaseInstallment> list = grouped.get(item.getComponentId());
            if (list == null) {
                list = new ArrayList<>();
                grouped.put(item.getComponentId(), list);
            }
            list.add(item);
        }
        return grouped;
    }

    private Map<String, Object> installmentPanel(ComponentNode component, List<FinanceDilrmp2ReleaseInstallment> saved) {
        Map<String, Object> panel = new LinkedHashMap<>();
        panel.put("componentId", component.getId());
        panel.put("componentName", component.getName());
        List<Map<String, String>> items = new ArrayList<>();
        int max = 0;
        if (saved != null) {
            for (FinanceDilrmp2ReleaseInstallment item : saved) {
                Map<String, String> view = new LinkedHashMap<>();
                view.put("id", item.getId() == null ? "" : item.getId().toString());
                view.put("name", item.getInstallmentName());
                view.put("fundReleased", formatAmount(item.getFundReleased()));
                view.put("releaseDate", item.getReleaseDate() == null ? "" : item.getReleaseDate().format(INSTALLMENT_DATE));
                view.put("releaseDateIso", item.getReleaseDate() == null ? "" : item.getReleaseDate().toString());
                items.add(view);
                if (item.getInstallmentNo() != null && item.getInstallmentNo() > max) {
                    max = item.getInstallmentNo();
                }
            }
        }
        panel.put("installments", items);
        panel.put("nextName", installmentName(max + 1));
        panel.put("installmentTotal", formatAmount(installmentTotal(saved)));
        return panel;
    }

    private void requireInstallmentTotal(List<FinanceDilrmp2ReleaseInstallment> existing, Long ignoreId,
                                         BigDecimal amount, BigDecimal limit) {
        BigDecimal total = amount == null ? BigDecimal.ZERO : amount;
        if (existing != null) {
            for (FinanceDilrmp2ReleaseInstallment item : existing) {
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
            throw new IllegalArgumentException("Total Released Installments cannot be greater than Revised Sanctioned Fund.");
        }
    }

    private BigDecimal installmentTotal(List<FinanceDilrmp2ReleaseInstallment> installments) {
        BigDecimal total = BigDecimal.ZERO;
        if (installments == null) {
            return total;
        }
        for (FinanceDilrmp2ReleaseInstallment item : installments) {
            if (item.getFundReleased() != null) {
                total = total.add(item.getFundReleased());
            }
        }
        return total;
    }

    private BigDecimal requireAmount(String value) {
        BigDecimal amount = parseAmount(value);
        if (amount == null) {
            throw new IllegalArgumentException("Fund Released is mandatory.");
        }
        return amount;
    }

    private BigDecimal parseAmount(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP);
            if (amount.signum() < 0) {
                throw new IllegalArgumentException("Fund Released must be a number.");
            }
            return amount;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Fund Released must be a number.");
        }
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

    private void requireReleasedWithinRevised(BigDecimal released, BigDecimal sanctioned, BigDecimal cancelled) {
        BigDecimal revisedAmount = revised(sanctioned, cancelled);
        BigDecimal revisedOrZero = revisedAmount == null ? BigDecimal.ZERO : revisedAmount;
        if (released.compareTo(revisedOrZero) > 0) {
            throw new IllegalArgumentException("Fund Released cannot be greater than Revised Sanctioned Fund.");
        }
    }

    private BigDecimal revised(BigDecimal sanctioned, BigDecimal cancelled) {
        if (sanctioned == null && cancelled == null) {
            return null;
        }
        BigDecimal sanctionedValue = sanctioned != null ? sanctioned : BigDecimal.ZERO;
        BigDecimal cancelledValue = cancelled != null ? cancelled : BigDecimal.ZERO;
        return sanctionedValue.subtract(cancelledValue);
    }

    private Map<String, Object> findInput(List<Map<String, Object>> inputs, Long componentId) {
        if (inputs == null || componentId == null) {
            return null;
        }
        for (Map<String, Object> input : inputs) {
            if (input.get("componentId") != null && componentId.equals(Long.valueOf(input.get("componentId").toString()))) {
                return input;
            }
        }
        return null;
    }

    private BigDecimal parseAmount(Map<String, Object> input, String field, String label, String serialNo, String componentName) {
        String raw = input == null || input.get(field) == null ? "" : input.get(field).toString().trim();
        if (raw.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " is not a valid amount for S. No. "
                    + serialNo + " (" + componentName + ").");
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException(label + " cannot be negative for S. No. "
                    + serialNo + " (" + componentName + ").");
        }
        if (amount.scale() > 2) {
            throw new IllegalArgumentException(label + " can have at most 2 decimal places for S. No. "
                    + serialNo + " (" + componentName + ").");
        }
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException(label + " is too large for S. No. "
                    + serialNo + " (" + componentName + ").");
        }
        return amount;
    }

    private BigDecimal blankToNull(BigDecimal amount) {
        return amount.signum() == 0 ? null : amount;
    }

    private String formatAmount(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private State resolveState(Long stateId) {
        if (stateId == null) {
            throw new IllegalArgumentException("Please select a State/UT.");
        }
        for (State state : stateService.findAllOrderByStateName()) {
            if (state.getId().equals(stateId)) {
                return state;
            }
        }
        throw new IllegalArgumentException("Invalid State/UT selected.");
    }

    public static class FinanceDilrmp2Form {
        private Long typeId;
        private String typeName;
        private Long stateId;
        private String stateName;
        private boolean saved;
        private List<Row> rows = new ArrayList<>();

        public Long getTypeId() { return typeId; }
        public void setTypeId(Long typeId) { this.typeId = typeId; }
        public String getTypeName() { return typeName; }
        public void setTypeName(String typeName) { this.typeName = typeName; }
        public Long getStateId() { return stateId; }
        public void setStateId(Long stateId) { this.stateId = stateId; }
        public String getStateName() { return stateName; }
        public void setStateName(String stateName) { this.stateName = stateName; }
        public boolean isSaved() { return saved; }
        public void setSaved(boolean saved) { this.saved = saved; }
        public List<Row> getRows() { return rows; }
        public void setRows(List<Row> rows) { this.rows = rows; }

        public static class Row {
            private int serialNo;
            private String serialLabel;
            private Long componentId;
            private String componentName;
            private int depth;
            private String fundSanctioned;
            private String amountCancelled;
            private String revisedSanctionedFund;
            private String fundReleased;
            private String installmentTotal;
            private String fundBalance;
            private boolean saved;

            public int getSerialNo() { return serialNo; }
            public void setSerialNo(int serialNo) { this.serialNo = serialNo; }
            public String getSerialLabel() { return serialLabel; }
            public void setSerialLabel(String serialLabel) { this.serialLabel = serialLabel; }
            public Long getComponentId() { return componentId; }
            public void setComponentId(Long componentId) { this.componentId = componentId; }
            public String getComponentName() { return componentName; }
            public void setComponentName(String componentName) { this.componentName = componentName; }
            public int getDepth() { return depth; }
            public void setDepth(int depth) { this.depth = depth; }
            public String getFundSanctioned() { return fundSanctioned; }
            public void setFundSanctioned(String fundSanctioned) { this.fundSanctioned = fundSanctioned; }
            public String getAmountCancelled() { return amountCancelled; }
            public void setAmountCancelled(String amountCancelled) { this.amountCancelled = amountCancelled; }
            public String getRevisedSanctionedFund() { return revisedSanctionedFund; }
            public void setRevisedSanctionedFund(String revisedSanctionedFund) { this.revisedSanctionedFund = revisedSanctionedFund; }
            public String getFundReleased() { return fundReleased; }
            public void setFundReleased(String fundReleased) { this.fundReleased = fundReleased; }
            public String getInstallmentTotal() { return installmentTotal; }
            public void setInstallmentTotal(String installmentTotal) { this.installmentTotal = installmentTotal; }
            public String getFundBalance() { return fundBalance; }
            public void setFundBalance(String fundBalance) { this.fundBalance = fundBalance; }
            public boolean isSaved() { return saved; }
            public void setSaved(boolean saved) { this.saved = saved; }
        }
    }
}
