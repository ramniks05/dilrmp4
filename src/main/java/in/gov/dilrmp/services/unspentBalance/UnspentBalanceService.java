package in.gov.dilrmp.services.unspentBalance;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.admin.MasterComponentType;
import in.gov.dilrmp.models.unspentBalance.UnspentBalance;
import in.gov.dilrmp.models.unspentBalance.UnspentBalanceRow;
import in.gov.dilrmp.repositories.unspentBalance.UnspentBalanceRepository;
import in.gov.dilrmp.services.adminService.MasterComponentService;
import in.gov.dilrmp.services.adminService.MasterComponentService.ComponentNode;
import in.gov.dilrmp.services.administrativeBoundry.StateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class UnspentBalanceService {

    public static final String UNIT_LABEL = "Rs. in crore";
    public static final String REPORT_TITLE = "Component-wise unspent balance under DILRMP";
    public static final String COMPONENT_TYPE_NAME = "Unspent Balance Data Entry";

    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");

    public static final class Component {
        private final String code;
        private final String serialNo;
        private final String name;
        private final String parentCode;

        Component(String code, String serialNo, String name, String parentCode) {
            this.code = code;
            this.serialNo = serialNo;
            this.name = name;
            this.parentCode = parentCode;
        }

        public String getCode() { return code; }
        public String getSerialNo() { return serialNo; }
        public String getName() { return name; }
        public String getParentCode() { return parentCode; }
    }

    @Value("${unspent-balance.as-on-date:2026-09-28}")
    private String asOnDateValue;

    @Autowired
    private UnspentBalanceRepository repository;

    @Autowired
    private StateService stateService;

    @Autowired
    private MasterComponentService masterComponentService;

    public String getComponentNote() {
        if (loadComponents().isEmpty()) {
            return "No components are available. Add Component Type \"" + COMPONENT_TYPE_NAME
                    + "\" in Master Components.";
        }
        return "Component names are loaded from Master Components for Component Type " + COMPONENT_TYPE_NAME + ".";
    }

    private List<Component> loadComponents() {
        List<Component> components = new ArrayList<>();
        String wanted = normalize(COMPONENT_TYPE_NAME);
        for (MasterComponentType type : masterComponentService.listTypes()) {
            if (type.getTypeName() == null || !wanted.equals(normalize(type.getTypeName()))) {
                continue;
            }
            for (ComponentNode node : masterComponentService.tree(type.getId())) {
                String parentCode = node.getParentId() == null ? null : String.valueOf(node.getParentId());
                components.add(new Component(String.valueOf(node.getId()), node.getSerialLabel(), node.getName(), parentCode));
            }
            break;
        }
        return components;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ENGLISH);
    }

    public LocalDate getAsOnDate() {
        return LocalDate.parse(asOnDateValue.trim());
    }

    public String getAsOnDateText() {
        return getAsOnDate().format(DISPLAY_DATE);
    }

    public String getAmountHeader() {
        return "Unspent Balance as on " + getAsOnDateText() + " (" + UNIT_LABEL + ")";
    }

    public List<State> getStates() {
        return stateService.findAllOrderByStateName();
    }

    public State resolveState(Long stateId) {
        if (stateId == null) {
            throw new IllegalArgumentException("Please select State / UT.");
        }
        return stateService.findAllOrderByStateName().stream()
                .filter(state -> state.getId().equals(stateId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid State / UT selected."));
    }

    public List<UnspentBalanceRow> getRows(Long stateId) {
        return buildRows(findSaved(stateId));
    }

    public Map<String, List<UnspentBalanceRow>> getRowsForAllStates() {
        Map<Long, List<UnspentBalance>> savedByState = new HashMap<>();
        for (UnspentBalance saved : repository.findByAsOnDate(getAsOnDate())) {
            savedByState.computeIfAbsent(saved.getStateId(), id -> new ArrayList<>()).add(saved);
        }
        Map<String, List<UnspentBalanceRow>> rowsByState = new LinkedHashMap<>();
        for (State state : getStates()) {
            rowsByState.put(state.getName(), buildRows(savedByState.getOrDefault(state.getId(), new ArrayList<>())));
        }
        return rowsByState;
    }

    public LocalDateTime getLastUpdatedOn(Long stateId) {
        LocalDateTime latest = null;
        for (UnspentBalance saved : findSaved(stateId)) {
            if (saved.getUpdatedOn() != null && (latest == null || saved.getUpdatedOn().isAfter(latest))) {
                latest = saved.getUpdatedOn();
            }
        }
        return latest;
    }

    private List<UnspentBalance> findSaved(Long stateId) {
        return repository.findByStateIdAndAsOnDateOrderByDisplayOrderAsc(stateId, getAsOnDate());
    }

    @Transactional
    public void save(Long stateId, Map<String, String> amountsByCode, String updatedBy) {
        State state = resolveState(stateId);
        LocalDate asOnDate = getAsOnDate();

        Map<String, UnspentBalance> byCode = new LinkedHashMap<>();
        Map<String, UnspentBalance> byName = new LinkedHashMap<>();
        indexSaved(findSaved(stateId), byCode, byName);

        List<Component> components = loadComponents();
        if (components.isEmpty()) {
            throw new IllegalArgumentException("No components are available. Add Component Type \""
                    + COMPONENT_TYPE_NAME + "\" in Master Components.");
        }
        LocalDateTime now = LocalDateTime.now();
        List<UnspentBalance> toSave = new ArrayList<>();
        for (int i = 0; i < components.size(); i++) {
            Component component = components.get(i);
            BigDecimal amount = parseAmount(component, amountsByCode != null ? amountsByCode.get(component.getCode()) : null);

            UnspentBalance entity = takeMatch(component, byCode, byName);
            if (entity == null) {
                entity = new UnspentBalance();
                entity.setStateId(state.getId());
                entity.setAsOnDate(asOnDate);
            }
            entity.setComponentCode(component.getCode());
            entity.setStateName(state.getName());
            entity.setDisplayOrder(i + 1);
            entity.setSerialNo(component.getSerialNo());
            entity.setComponentName(component.getName());
            entity.setUnspentBalance(amount);
            entity.setUpdatedBy(updatedBy);
            entity.setUpdatedOn(now);
            toSave.add(entity);
        }
        for (UnspentBalance saved : byCode.values()) {
            if (amountsByCode != null && amountsByCode.containsKey(saved.getComponentCode())) {
                saved.setUnspentBalance(parseAmount(saved.getSerialNo(), saved.getComponentName(),
                        amountsByCode.get(saved.getComponentCode())));
                saved.setUpdatedBy(updatedBy);
                saved.setUpdatedOn(now);
                toSave.add(saved);
            }
        }
        repository.saveAll(toSave);
    }

    private BigDecimal parseAmount(Component component, String value) {
        return parseAmount(component.getSerialNo(), component.getName(), value);
    }

    private BigDecimal parseAmount(String serialNo, String name, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String label = "[" + serialNo + "] " + name;
        BigDecimal amount;
        try {
            amount = new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid amount for " + label + ".");
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Unspent balance cannot be negative for " + label + ".");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Amount is too large for " + label + ".");
        }
        return amount;
    }

    private void indexSaved(List<UnspentBalance> savedRows,
                           Map<String, UnspentBalance> byCode,
                           Map<String, UnspentBalance> byName) {
        for (UnspentBalance saved : savedRows) {
            if (saved.getComponentCode() != null) {
                byCode.put(saved.getComponentCode(), saved);
            }
            String key = nameKey(saved.getComponentName());
            if (!key.isEmpty()) {
                byName.putIfAbsent(key, saved);
            }
        }
    }

    private UnspentBalance takeMatch(Component component,
                                     Map<String, UnspentBalance> byCode,
                                     Map<String, UnspentBalance> byName) {
        UnspentBalance byId = byCode.remove(component.getCode());
        if (byId != null) {
            byName.remove(nameKey(byId.getComponentName()));
            return byId;
        }
        UnspentBalance named = byName.remove(nameKey(component.getName()));
        if (named == null) {
            return null;
        }
        byCode.remove(named.getComponentCode());
        return named;
    }

    private String nameKey(String name) {
        String value = normalize(name);
        String suffix = " (dilrmp 2.0)";
        if (value.endsWith(suffix)) {
            value = value.substring(0, value.length() - suffix.length()).trim();
        }
        return value;
    }

    private List<UnspentBalanceRow> buildRows(List<UnspentBalance> savedRows) {
        Map<String, UnspentBalance> byCode = new LinkedHashMap<>();
        Map<String, UnspentBalance> byName = new LinkedHashMap<>();
        indexSaved(savedRows, byCode, byName);

        List<UnspentBalanceRow> rows = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Component component : loadComponents()) {
            UnspentBalance saved = takeMatch(component, byCode, byName);
            BigDecimal amount = saved == null ? null : saved.getUnspentBalance();
            if (amount != null) {
                total = total.add(amount);
            }
            String type = component.getParentCode() != null ? UnspentBalanceRow.TYPE_SUB_ITEM : UnspentBalanceRow.TYPE_ITEM;
            rows.add(new UnspentBalanceRow(type, component.getCode(), null, component.getParentCode(),
                    component.getSerialNo(), component.getName(), amount));
        }
        for (UnspentBalance saved : byCode.values()) {
            if (saved.getUnspentBalance() != null) {
                total = total.add(saved.getUnspentBalance());
            }
            rows.add(new UnspentBalanceRow(UnspentBalanceRow.TYPE_ITEM, saved.getComponentCode(), null, null,
                    saved.getSerialNo() == null ? "" : saved.getSerialNo(), saved.getComponentName(),
                    saved.getUnspentBalance()));
        }
        rows.add(new UnspentBalanceRow(UnspentBalanceRow.TYPE_TOTAL, "TOTAL", null, null, "", "Total", total));
        return rows;
    }
}
