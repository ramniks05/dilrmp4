package in.gov.dilrmp.services.finance;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.admin.MasterComponentType;
import in.gov.dilrmp.models.finance.FinanceDilrmp2Expenditure;
import in.gov.dilrmp.repositories.finance.FinanceDilrmp2ExpenditureRepository;
import in.gov.dilrmp.services.adminService.MasterComponentService;
import in.gov.dilrmp.services.adminService.MasterComponentService.ComponentNode;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class FinanceDilrmp2ExpenditureService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private static final String FINANCE_EXPENDITURE_TYPE = "finance expenditure";

    private final FinanceDilrmp2ExpenditureRepository repository;
    private final MasterComponentService componentService;
    private final StateService stateService;
    private final EntityManager entityManager;

    public FinanceDilrmp2ExpenditureService(FinanceDilrmp2ExpenditureRepository repository,
                                            MasterComponentService componentService,
                                            StateService stateService,
                                            EntityManager entityManager) {
        this.repository = repository;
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
            rows.add(toRow(i + 1, component.getSerialLabel(), component, match));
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
            throw new IllegalArgumentException("Select a Component Type whose name contains Finance Expenditure.");
        }
        return type;
    }

    private boolean isFinanceExpenditureType(String name) {
        return normalize(name).contains(FINANCE_EXPENDITURE_TYPE);
    }

    private String normalize(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ENGLISH);
    }

    private FinanceDilrmp2Form.Row toRow(int serialNo, String serialLabel, ComponentNode component, FinanceDilrmp2Expenditure saved) {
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
        row.setRevisedSanctionedFund(formatAmount(revised(sanctioned, cancelled)));
        row.setFundReleased(formatAmount(saved != null ? saved.getFundReleased() : null));
        return row;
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
        }
    }
}
