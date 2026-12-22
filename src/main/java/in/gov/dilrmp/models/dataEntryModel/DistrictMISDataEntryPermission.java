package in.gov.dilrmp.models.dataEntryModel;

import in.gov.dilrmp.models.administrativeBoundry.District;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Data
@Entity
@Table(name = "district_mis_data_entry_permission",
        uniqueConstraints = {@UniqueConstraint(columnNames = {"district_id"})})
public class DistrictMISDataEntryPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id", nullable = false)
    private District district;

    @Column(name = "allow_decrease", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecrease = false;

    @Column(name = "decrease_allowed_until")
    private LocalDateTime decreaseAllowedUntil;

    @Column(name = "allow_decrease_tehsils_villages", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseTehsilsVillages = false;

    @Column(name = "allow_decrease_clr", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseClr = false;

    @Column(name = "allow_decrease_map_digitization", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseMapDigitization = false;

    @Column(name = "allow_decrease_mrr", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseMrr = false;

    @Column(name = "allow_decrease_survey", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseSurvey = false;

    @Column(name = "allow_decrease_ercms", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseErcms = false;

    @Column(name = "allow_decrease_aadhaar", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseAadhaar = false;

    @Column(name = "allow_decrease_legacy_digitization", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseLegacyDigitization = false;

    @Column(name = "allow_decrease_legacy_revenue", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseLegacyRevenue = false;

    @Column(name = "allow_decrease_sro", nullable = false, columnDefinition = "boolean default false")
    private boolean allowDecreaseSro = false;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "district_mis_field_permission",
            joinColumns = @JoinColumn(name = "permission_id"))
    @Column(name = "field_name", nullable = false, length = 80)
    private Set<String> allowedDecreaseFields = new LinkedHashSet<String>();

    public boolean isComponentAllowed(DistrictMisComponent component) {
        if (component == null) {
            return false;
        }
        switch (component) {
            case TEHSILS_VILLAGES:
                return allowDecreaseTehsilsVillages;
            case CLR:
                return allowDecreaseClr;
            case MAP_DIGITIZATION:
                return allowDecreaseMapDigitization;
            case MRR:
                return allowDecreaseMrr;
            case SURVEY:
                return allowDecreaseSurvey;
            case ERCMS:
                return allowDecreaseErcms;
            case AADHAAR:
                return allowDecreaseAadhaar;
            case LEGACY_DIGITIZATION:
                return allowDecreaseLegacyDigitization;
            case LEGACY_REVENUE:
                return allowDecreaseLegacyRevenue;
            case SRO:
                return allowDecreaseSro;
            default:
                return false;
        }
    }

    public void setComponentAllowed(DistrictMisComponent component, boolean allowed) {
        if (component == null) {
            return;
        }
        switch (component) {
            case TEHSILS_VILLAGES:
                allowDecreaseTehsilsVillages = allowed;
                break;
            case CLR:
                allowDecreaseClr = allowed;
                break;
            case MAP_DIGITIZATION:
                allowDecreaseMapDigitization = allowed;
                break;
            case MRR:
                allowDecreaseMrr = allowed;
                break;
            case SURVEY:
                allowDecreaseSurvey = allowed;
                break;
            case ERCMS:
                allowDecreaseErcms = allowed;
                break;
            case AADHAAR:
                allowDecreaseAadhaar = allowed;
                break;
            case LEGACY_DIGITIZATION:
                allowDecreaseLegacyDigitization = allowed;
                break;
            case LEGACY_REVENUE:
                allowDecreaseLegacyRevenue = allowed;
                break;
            case SRO:
                allowDecreaseSro = allowed;
                break;
            default:
                break;
        }
    }

    public boolean anyComponentAllowed() {
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            if (isComponentAllowed(component)) {
                return true;
            }
        }
        return false;
    }

    public boolean allComponentsAllowed() {
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            if (!isComponentAllowed(component)) {
                return false;
            }
        }
        return true;
    }

    public void setAllComponents(boolean allowed) {
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            setComponentAllowed(component, allowed);
        }
        allowDecrease = allowed;
    }

    public Set<String> allowedComponentKeys() {
        Set<String> keys = new LinkedHashSet<String>();
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            if (isComponentAllowed(component)) {
                keys.add(component.getKey());
            }
        }
        return keys;
    }

    public Set<String> allowedFieldNames() {
        Set<String> names = new LinkedHashSet<String>();
        if (allowedDecreaseFields != null) {
            for (String fieldName : allowedDecreaseFields) {
                if (DistrictMisRestrictedField.fromProperty(fieldName) != null) {
                    names.add(fieldName);
                }
            }
        }
        return names;
    }

    public void setAllowedFieldNames(Set<String> fieldNames) {
        if (allowedDecreaseFields == null) {
            allowedDecreaseFields = new LinkedHashSet<String>();
        }
        allowedDecreaseFields.clear();
        if (fieldNames != null) {
            for (String fieldName : fieldNames) {
                if (DistrictMisRestrictedField.fromProperty(fieldName) != null) {
                    allowedDecreaseFields.add(fieldName);
                }
            }
        }
        syncComponentFlagsFromFields();
        allowDecrease = !allowedDecreaseFields.isEmpty();
    }

    public void expandComponentFlagsToFields() {
        Set<String> expanded = new LinkedHashSet<String>();
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            if (isComponentAllowed(component)) {
                expanded.addAll(DistrictMisRestrictedField.propertyNamesFor(component));
            }
        }
        setAllowedFieldNames(expanded);
    }

    private void syncComponentFlagsFromFields() {
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            boolean anyField = false;
            for (String propertyName : DistrictMisRestrictedField.propertyNamesFor(component)) {
                if (allowedDecreaseFields.contains(propertyName)) {
                    anyField = true;
                    break;
                }
            }
            setComponentAllowed(component, anyField);
        }
    }
}
