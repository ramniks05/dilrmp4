package in.gov.dilrmp.models.dataEntryModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Restricted District MIS questions. The permission key is the DistrictMISDataEntry property name.
 */
public final class DistrictMisRestrictedField {

    private final String propertyName;
    private final String questionNo;
    private final String label;
    private final DistrictMisComponent component;
    private final boolean hidden;

    private DistrictMisRestrictedField(String propertyName, String questionNo, String label,
                                       DistrictMisComponent component, boolean hidden) {
        this.propertyName = propertyName;
        this.questionNo = questionNo;
        this.label = label;
        this.component = component;
        this.hidden = hidden;
    }

    public String getPropertyName() {
        return propertyName;
    }

    public String getQuestionNo() {
        return questionNo;
    }

    public String getLabel() {
        return label;
    }

    public DistrictMisComponent getComponent() {
        return component;
    }

    public boolean isHidden() {
        return hidden;
    }

    public String getDisplayLabel() {
        return "[" + questionNo + "] " + label;
    }

    private static final List<DistrictMisRestrictedField> ALL = buildAll();
    private static final Map<String, DistrictMisRestrictedField> BY_PROPERTY = indexByProperty();

    public static List<DistrictMisRestrictedField> all() {
        return ALL;
    }

    public static List<DistrictMisRestrictedField> visible() {
        List<DistrictMisRestrictedField> visible = new ArrayList<DistrictMisRestrictedField>();
        for (DistrictMisRestrictedField field : ALL) {
            if (!field.hidden) {
                visible.add(field);
            }
        }
        return Collections.unmodifiableList(visible);
    }

    public static DistrictMisRestrictedField fromProperty(String propertyName) {
        if (propertyName == null) {
            return null;
        }
        return BY_PROPERTY.get(propertyName.trim());
    }

    public static Set<String> allPropertyNames() {
        return new LinkedHashSet<String>(BY_PROPERTY.keySet());
    }

    public static Set<String> visiblePropertyNames() {
        Set<String> names = new LinkedHashSet<String>();
        for (DistrictMisRestrictedField field : visible()) {
            names.add(field.propertyName);
        }
        return names;
    }

    public static Set<String> propertyNamesFor(DistrictMisComponent component) {
        Set<String> names = new LinkedHashSet<String>();
        if (component == null) {
            return names;
        }
        for (DistrictMisRestrictedField field : ALL) {
            if (field.component == component) {
                names.add(field.propertyName);
            }
        }
        return names;
    }

    public static List<String> labelsFor(Set<String> propertyNames) {
        List<String> labels = new ArrayList<String>();
        if (propertyNames == null) {
            return labels;
        }
        for (DistrictMisRestrictedField field : ALL) {
            if (!field.hidden && propertyNames.contains(field.propertyName)) {
                labels.add(field.getDisplayLabel());
            }
        }
        return labels;
    }

    public static Map<DistrictMisComponent, List<DistrictMisRestrictedField>> visibleByComponent() {
        Map<DistrictMisComponent, List<DistrictMisRestrictedField>> grouped =
                new LinkedHashMap<DistrictMisComponent, List<DistrictMisRestrictedField>>();
        for (DistrictMisComponent component : DistrictMisComponent.values()) {
            grouped.put(component, new ArrayList<DistrictMisRestrictedField>());
        }
        for (DistrictMisRestrictedField field : visible()) {
            grouped.get(field.component).add(field);
        }
        return grouped;
    }

    private static List<DistrictMisRestrictedField> buildAll() {
        List<DistrictMisRestrictedField> fields = new ArrayList<DistrictMisRestrictedField>();
        fields.add(visible("totalTehsils", "2", "Total number of Tehsils", DistrictMisComponent.TEHSILS_VILLAGES));
        fields.add(visible("totalVillages", "3", "Total number of Villages", DistrictMisComponent.TEHSILS_VILLAGES));
        fields.add(visible("villagesComputerizationCompleted", "4", "Villages where computerization of Land Records is completed", DistrictMisComponent.CLR));
        fields.add(visible("totalRoR", "5", "Total number of Record of Rights (RoR)", DistrictMisComponent.CLR));
        fields.add(visible("rorComputerized", "6", "Number of RoR Computerized", DistrictMisComponent.CLR));
        fields.add(visible("rorWithCadastralMap", "6.1", "Number of RoR Linked with Cadastral Map", DistrictMisComponent.CLR));
        fields.add(visible("totalLandOwners", "7", "Total number of land owners", DistrictMisComponent.CLR));
        fields.add(visible("totalCadastralMaps", "11", "Total number of Cadastral Maps", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("digitizedCadastralMaps", "12", "Number of Digitized Cadastral Maps", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("totalFMBs", "13", "Total number of FMBs", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("digitizedFMBs", "14", "Number of Digitized FMBs", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("totalTippans", "15", "Total number of Tippans", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("digitizedTippans", "16", "Number of Digitized Tippans", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("villagesLinkedWithRoR", "17", "Villages where maps/FMBs/Tippans are linked with RoR", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("villagesUpdatedBasedOnMutation", "18", "No. of Villages Where Cadastral Maps / FMBs / Tippans Have Been Updated to Reflect Current Ownership as on 31-03-2026", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("villagesUpdatedCurrentOwnershipAsOnDate", "19", "No. of Villages Where Cadastral Maps / FMBs / Tippans Have Been Updated to Reflect Current Ownership as on Date", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("villagesGeoreferenced", "20", "Villages where maps/FMBs/Tippans are geo-referenced", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("totalLandParcels", "22", "Total number of Land Parcels", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("georeferencedLandParcels", "23", "Number of Geo-Referenced Land Parcels", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("villagesWithULIPN", "24", "Villages where ULPIN has been assigned", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("landParcelsWithULIPN", "25", "Land Parcels to which ULPIN has been assigned", DistrictMisComponent.MAP_DIGITIZATION));
        fields.add(visible("mrrSanctioned", "26", "Number of MRR Sanctioned", DistrictMisComponent.MRR));
        fields.add(visible("mrrCompleted", "27", "Number of MRR Completed", DistrictMisComponent.MRR));
        fields.add(visible("totalRuralRevenueArea", "28", "Total Rural Revenue Area (Sq.Km)", DistrictMisComponent.SURVEY));
        fields.add(visible("areaSanctionedForSurvey", "29", "Area Sanctioned for Survey/Re-survey (Sq.Km.)", DistrictMisComponent.SURVEY));
        fields.add(visible("villagesDroneFlyingCompleted", "30", "Villages where drone flying completed", DistrictMisComponent.SURVEY));
        fields.add(visible("areaDroneFlyingCompleted", "31", "Area of villages where drone flying completed (Sq. Km)", DistrictMisComponent.SURVEY));
        fields.add(visible("villagesMap1Generated", "32", "Villages where Map 1 is generated", DistrictMisComponent.SURVEY));
        fields.add(visible("areaMap1Generated", "32 (a)", "Area of villages where Map 1 is generated (Sq. Km)", DistrictMisComponent.SURVEY));
        fields.add(visible("villagesDraftMapPublished", "33", "Villages where draft map is published", DistrictMisComponent.SURVEY));
        fields.add(visible("areaDraftMapPublished", "33 (a)", "Area of villages where draft map is published and objections invited (Sq. Km)", DistrictMisComponent.SURVEY));
        fields.add(visible("villagesFinalPromulgationDone", "34", "Villages where final Promulgation done", DistrictMisComponent.SURVEY));
        fields.add(visible("areaFinalPromulgationDone", "34 (a)", "Area of villages where final promulgation is done (Sq. Km)", DistrictMisComponent.SURVEY));
        fields.add(visible("villagesSurveySanctionNotStarted", "35", "Villages where survey is sanctioned but not yet started", DistrictMisComponent.SURVEY));
        fields.add(visible("areaSurveySanctionNotStarted", "36", "Area of villages where survey is sanctioned but not yet started (Sq. Km)", DistrictMisComponent.SURVEY));
        fields.add(visible("totalRevenueCourts", "37", "Total number of Revenue Courts", DistrictMisComponent.ERCMS));
        fields.add(visible("revenueCourtsComputerized", "38", "Number of Revenue Courts computerized/online", DistrictMisComponent.ERCMS));
        fields.add(visible("villagesWithRoRLinkedAadhaar", "39", "Villages where at least 1 RoR linked with Aadhaar", DistrictMisComponent.AADHAAR));
        fields.add(visible("villagesWith100PercentRoRLinkedAadhaar", "40", "Villages where 100% RoR linked with Aadhaar", DistrictMisComponent.AADHAAR));
        fields.add(visible("rorLinkedWithAadhaar", "41", "Number of RoR linked with Aadhaar", DistrictMisComponent.AADHAAR));
        fields.add(visible("rorLinkedWithMobileNumber", "42", "Number of RoR linked with Mobile Number", DistrictMisComponent.AADHAAR));
        fields.add(visible("rorLinkedWithAddress", "43", "Number of RoR linked with Address", DistrictMisComponent.AADHAAR));
        fields.add(visible("landOwnersAadhar", "44", "Number of Land owners linked with Aadhaar", DistrictMisComponent.AADHAAR));
        fields.add(visible("landOwnersLinkedWithMobile", "45", "Number of Land owners linked with Mobile Number", DistrictMisComponent.AADHAAR));
        fields.add(visible("landOwnersLinkedWithAddress", "46", "Number of Land owners linked with Address", DistrictMisComponent.AADHAAR));
        fields.add(visible("legacyTotalPages", "47", "Total Legacy Registered Documents (Pages)", DistrictMisComponent.LEGACY_DIGITIZATION));
        fields.add(visible("legacyDigitisedStateFundsPages", "48", "Legacy Registered Documents digitized from State/UT funds (Pages)", DistrictMisComponent.LEGACY_DIGITIZATION));
        fields.add(visible("legacyDigitisedDilrmpFundsPages", "49", "Legacy Registered Documents completed from DILRMP funds (Pages)", DistrictMisComponent.LEGACY_DIGITIZATION));
        fields.add(visible("legacyTotalDigitisedPages", "50", "Total Legacy Registered Documents Digitized (Pages)", DistrictMisComponent.LEGACY_DIGITIZATION));
        fields.add(visible("revenueLegacyTotalPages", "52", "Total Legacy Revenue Records (Pages)", DistrictMisComponent.LEGACY_REVENUE));
        fields.add(visible("revenueLegacyDigitisedStateFundsPages", "53", "Legacy Revenue Records digitized from State/UT funds (Pages)", DistrictMisComponent.LEGACY_REVENUE));
        fields.add(visible("revenueLegacyDigitisedDilrmpFundsPages", "54", "Legacy Revenue Records completed from DILRMP funds (Pages)", DistrictMisComponent.LEGACY_REVENUE));
        fields.add(visible("totalSRO", "SRO.1", "Total number of SROs in the District", DistrictMisComponent.SRO));
        fields.add(visible("sroComputerized", "SRO.2", "Number of SROs using online registration application", DistrictMisComponent.SRO));
        fields.add(visible("srosModernisedStateFunds", "SRO.3", "SROs Modernized from State/UT funds/PPP", DistrictMisComponent.SRO));
        fields.add(visible("srosModernisedDilrmpFunds", "SRO.4", "SROs Modernized from DILRMP funds", DistrictMisComponent.SRO));
        return Collections.unmodifiableList(fields);
    }

    private static DistrictMisRestrictedField visible(String propertyName, String questionNo, String label,
                                                      DistrictMisComponent component) {
        return new DistrictMisRestrictedField(propertyName, questionNo, label, component, false);
    }

    private static DistrictMisRestrictedField hidden(String propertyName, String questionNo, String label,
                                                     DistrictMisComponent component) {
        return new DistrictMisRestrictedField(propertyName, questionNo, label, component, true);
    }

    private static Map<String, DistrictMisRestrictedField> indexByProperty() {
        Map<String, DistrictMisRestrictedField> map = new LinkedHashMap<String, DistrictMisRestrictedField>();
        for (DistrictMisRestrictedField field : ALL) {
            map.put(field.propertyName, field);
        }
        return Collections.unmodifiableMap(map);
    }
}
