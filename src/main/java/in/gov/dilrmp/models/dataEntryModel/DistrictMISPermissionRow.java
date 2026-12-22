package in.gov.dilrmp.models.dataEntryModel;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DistrictMISPermissionRow {
    private Long districtId;
    private String districtName;
    private boolean allowDecrease;
    private String permissionTypeLabel;
    private Map<String, Boolean> fieldAllowDecrease = new LinkedHashMap<String, Boolean>();

    public boolean isFieldAllowed(String propertyName) {
        return fieldAllowDecrease != null && Boolean.TRUE.equals(fieldAllowDecrease.get(propertyName));
    }

    public boolean isAllFieldsAllowed() {
        if (fieldAllowDecrease == null || fieldAllowDecrease.isEmpty()) {
            return false;
        }
        for (DistrictMisRestrictedField field : DistrictMisRestrictedField.visible()) {
            if (!Boolean.TRUE.equals(fieldAllowDecrease.get(field.getPropertyName()))) {
                return false;
            }
        }
        return true;
    }

    public int getAllowedFieldCount() {
        int count = 0;
        if (fieldAllowDecrease == null) {
            return 0;
        }
        for (DistrictMisRestrictedField field : DistrictMisRestrictedField.visible()) {
            if (Boolean.TRUE.equals(fieldAllowDecrease.get(field.getPropertyName()))) {
                count++;
            }
        }
        return count;
    }

    public boolean isAllComponentsAllowed() {
        return isAllFieldsAllowed();
    }
}
