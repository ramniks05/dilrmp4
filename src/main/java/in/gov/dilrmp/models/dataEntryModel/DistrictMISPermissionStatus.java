package in.gov.dilrmp.models.dataEntryModel;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DistrictMISPermissionStatus {
    private boolean allowDecrease;
    private LocalDateTime decreaseAllowedUntil;
    private String decreaseAllowedUntilDisplay;
    private boolean permissionJustExpired;
    private Set<String> decreaseAllowedFields = new LinkedHashSet<String>();

    public DistrictMISPermissionStatus(boolean allowDecrease, LocalDateTime decreaseAllowedUntil,
                                       String decreaseAllowedUntilDisplay, boolean permissionJustExpired) {
        this(allowDecrease, decreaseAllowedUntil, decreaseAllowedUntilDisplay, permissionJustExpired,
                new LinkedHashSet<String>());
    }

    public static DistrictMISPermissionStatus increaseOnly() {
        return new DistrictMISPermissionStatus(false, null, null, false, new LinkedHashSet<String>());
    }

    public static DistrictMISPermissionStatus increaseOnlyExpired() {
        return new DistrictMISPermissionStatus(false, null, null, true, new LinkedHashSet<String>());
    }

    public boolean isFieldDecreaseAllowed(String propertyName) {
        return allowDecrease && decreaseAllowedFields != null && decreaseAllowedFields.contains(propertyName);
    }

    public boolean isAllFieldsAllowed() {
        return allowDecrease && decreaseAllowedFields != null
                && decreaseAllowedFields.containsAll(DistrictMisRestrictedField.visiblePropertyNames());
    }

    public String getDecreaseAllowedFieldsCsv() {
        return joinCsv(decreaseAllowedFields);
    }

    public Set<String> getDecreaseAllowedFields() {
        return decreaseAllowedFields == null
                ? Collections.<String>emptySet()
                : decreaseAllowedFields;
    }

    public Set<String> getDecreaseAllowedComponents() {
        Set<String> components = new LinkedHashSet<String>();
        if (decreaseAllowedFields == null) {
            return components;
        }
        for (DistrictMisRestrictedField field : DistrictMisRestrictedField.all()) {
            if (decreaseAllowedFields.contains(field.getPropertyName())) {
                components.add(field.getComponent().getKey());
            }
        }
        return components;
    }

    public String getDecreaseAllowedComponentsCsv() {
        return joinCsv(getDecreaseAllowedComponents());
    }

    public boolean isComponentDecreaseAllowed(String componentKey) {
        return getDecreaseAllowedComponents().contains(componentKey);
    }

    public boolean isAllComponentsAllowed() {
        return isAllFieldsAllowed();
    }

    private String joinCsv(Set<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder csv = new StringBuilder();
        for (String value : values) {
            if (csv.length() > 0) {
                csv.append(',');
            }
            csv.append(value);
        }
        return csv.toString();
    }
}
