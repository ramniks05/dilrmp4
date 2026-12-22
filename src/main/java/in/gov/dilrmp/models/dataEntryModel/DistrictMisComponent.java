package in.gov.dilrmp.models.dataEntryModel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The 10 District MIS data-entry components that can receive Increase &amp; Decrease permission.
 */
public enum DistrictMisComponent {
    TEHSILS_VILLAGES("TEHSILS_VILLAGES", "District/Tehsils/Villages"),
    CLR("CLR", "CLR"),
    MAP_DIGITIZATION("MAP_DIGITIZATION", "Map Digitization"),
    MRR("MRR", "MRR"),
    SURVEY("SURVEY", "Survey"),
    ERCMS("ERCMS", "e-RCMS"),
    AADHAAR("AADHAAR", "Aadhaar Linkage"),
    LEGACY_DIGITIZATION("LEGACY_DIGITIZATION", "Legacy Digitization"),
    LEGACY_REVENUE("LEGACY_REVENUE", "Legacy Revenue Records"),
    SRO("SRO", "SRO Modernization");

    private final String key;
    private final String label;

    DistrictMisComponent(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String getKey() {
        return key;
    }

    public String getLabel() {
        return label;
    }

    public static List<DistrictMisComponent> all() {
        return Collections.unmodifiableList(Arrays.asList(values()));
    }

    public static DistrictMisComponent fromKey(String key) {
        if (key == null) {
            return null;
        }
        for (DistrictMisComponent component : values()) {
            if (component.key.equalsIgnoreCase(key.trim())) {
                return component;
            }
        }
        return null;
    }

    public static Set<String> allKeys() {
        Set<String> keys = new LinkedHashSet<String>();
        for (DistrictMisComponent component : values()) {
            keys.add(component.key);
        }
        return keys;
    }

    public static List<String> labelsFor(Set<String> keys) {
        List<String> labels = new ArrayList<String>();
        if (keys == null) {
            return labels;
        }
        for (DistrictMisComponent component : values()) {
            if (keys.contains(component.key)) {
                labels.add(component.label);
            }
        }
        return labels;
    }
}
