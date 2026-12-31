package in.gov.dilrmp.utils;

import in.gov.dilrmp.models.dataEntryModel.DistrictMISDataEntry;
import in.gov.dilrmp.models.dataEntryModel.DistrictMisRestrictedField;

import java.util.Collections;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Enforces increase-only updates for restricted District MIS questions.
 * A decrease is kept only when that question's DistrictMISDataEntry property is permitted.
 */
public final class DistrictMISIncreaseOnlyEnforcer {

    private DistrictMISIncreaseOnlyEnforcer() {
    }

    public static int enforce(DistrictMISDataEntry incoming, DistrictMISDataEntry existing, boolean allowDecrease) {
        return enforce(incoming, existing, allowDecrease
                ? DistrictMisRestrictedField.allPropertyNames()
                : Collections.<String>emptySet());
    }

    public static int enforce(DistrictMISDataEntry incoming, DistrictMISDataEntry existing, Set<String> decreaseAllowedFields) {
        if (existing == null) {
            return 0;
        }
        Set<String> allowed = decreaseAllowedFields == null
                ? Collections.<String>emptySet()
                : decreaseAllowedFields;
        int reverted = 0;
        reverted += enforceUnlessAllowed(allowed, "totalTehsils", existing.getTotalTehsils(), incoming.getTotalTehsils(), incoming::setTotalTehsils);
        reverted += enforceUnlessAllowed(allowed, "totalVillages", existing.getTotalVillages(), incoming.getTotalVillages(), incoming::setTotalVillages);
        reverted += enforceUnlessAllowed(allowed, "villagesComputerizationCompleted", existing.getVillagesComputerizationCompleted(), incoming.getVillagesComputerizationCompleted(), incoming::setVillagesComputerizationCompleted);
        reverted += enforceUnlessAllowed(allowed, "totalRoR", existing.getTotalRoR(), incoming.getTotalRoR(), incoming::setTotalRoR);
        reverted += enforceUnlessAllowed(allowed, "rorComputerized", existing.getRorComputerized(), incoming.getRorComputerized(), incoming::setRorComputerized);
        reverted += enforceUnlessAllowed(allowed, "rorWithCadastralMap", existing.getRorWithCadastralMap(), incoming.getRorWithCadastralMap(), incoming::setRorWithCadastralMap);
        reverted += enforceUnlessAllowed(allowed, "totalLandOwners", existing.getTotalLandOwners(), incoming.getTotalLandOwners(), incoming::setTotalLandOwners);
        reverted += enforceUnlessAllowed(allowed, "totalCadastralMaps", existing.getTotalCadastralMaps(), incoming.getTotalCadastralMaps(), incoming::setTotalCadastralMaps);
        reverted += enforceUnlessAllowed(allowed, "digitizedCadastralMaps", existing.getDigitizedCadastralMaps(), incoming.getDigitizedCadastralMaps(), incoming::setDigitizedCadastralMaps);
        reverted += enforceUnlessAllowed(allowed, "totalFMBs", existing.getTotalFMBs(), incoming.getTotalFMBs(), incoming::setTotalFMBs);
        reverted += enforceUnlessAllowed(allowed, "digitizedFMBs", existing.getDigitizedFMBs(), incoming.getDigitizedFMBs(), incoming::setDigitizedFMBs);
        reverted += enforceUnlessAllowed(allowed, "totalTippans", existing.getTotalTippans(), incoming.getTotalTippans(), incoming::setTotalTippans);
        reverted += enforceUnlessAllowed(allowed, "digitizedTippans", existing.getDigitizedTippans(), incoming.getDigitizedTippans(), incoming::setDigitizedTippans);
        reverted += enforceUnlessAllowed(allowed, "villagesLinkedWithRoR", existing.getVillagesLinkedWithRoR(), incoming.getVillagesLinkedWithRoR(), incoming::setVillagesLinkedWithRoR);
        reverted += enforceUnlessAllowed(allowed, "villagesUpdatedBasedOnMutation", existing.getVillagesUpdatedBasedOnMutation(), incoming.getVillagesUpdatedBasedOnMutation(), incoming::setVillagesUpdatedBasedOnMutation);
        reverted += enforceUnlessAllowed(allowed, "villagesUpdatedCurrentOwnershipAsOnDate", existing.getVillagesUpdatedCurrentOwnershipAsOnDate(), incoming.getVillagesUpdatedCurrentOwnershipAsOnDate(), incoming::setVillagesUpdatedCurrentOwnershipAsOnDate);
        reverted += enforceUnlessAllowed(allowed, "villagesGeoreferenced", existing.getVillagesGeoreferenced(), incoming.getVillagesGeoreferenced(), incoming::setVillagesGeoreferenced);
        reverted += enforceUnlessAllowed(allowed, "totalLandParcels", existing.getTotalLandParcels(), incoming.getTotalLandParcels(), incoming::setTotalLandParcels);
        reverted += enforceUnlessAllowed(allowed, "georeferencedLandParcels", existing.getGeoreferencedLandParcels(), incoming.getGeoreferencedLandParcels(), incoming::setGeoreferencedLandParcels);
        reverted += enforceUnlessAllowed(allowed, "villagesWithULIPN", existing.getVillagesWithULIPN(), incoming.getVillagesWithULIPN(), incoming::setVillagesWithULIPN);
        reverted += enforceUnlessAllowed(allowed, "landParcelsWithULIPN", existing.getLandParcelsWithULIPN(), incoming.getLandParcelsWithULIPN(), incoming::setLandParcelsWithULIPN);
        reverted += enforceUnlessAllowed(allowed, "mrrSanctioned", existing.getMrrSanctioned(), incoming.getMrrSanctioned(), incoming::setMrrSanctioned);
        reverted += enforceUnlessAllowed(allowed, "mrrCompleted", existing.getMrrCompleted(), incoming.getMrrCompleted(), incoming::setMrrCompleted);
        reverted += enforceDoubleUnlessAllowed(allowed, "totalRuralRevenueArea", existing.getTotalRuralRevenueArea(), incoming.getTotalRuralRevenueArea(), incoming::setTotalRuralRevenueArea);
        reverted += enforceDoubleUnlessAllowed(allowed, "areaSanctionedForSurvey", existing.getAreaSanctionedForSurvey(), incoming.getAreaSanctionedForSurvey(), incoming::setAreaSanctionedForSurvey);
        reverted += enforceUnlessAllowed(allowed, "villagesDroneFlyingCompleted", existing.getVillagesDroneFlyingCompleted(), incoming.getVillagesDroneFlyingCompleted(), incoming::setVillagesDroneFlyingCompleted);
        reverted += enforceDoubleUnlessAllowed(allowed, "areaDroneFlyingCompleted", existing.getAreaDroneFlyingCompleted(), incoming.getAreaDroneFlyingCompleted(), incoming::setAreaDroneFlyingCompleted);
        reverted += enforceUnlessAllowed(allowed, "villagesMap1Generated", existing.getVillagesMap1Generated(), incoming.getVillagesMap1Generated(), incoming::setVillagesMap1Generated);
        reverted += enforceDoubleUnlessAllowed(allowed, "areaMap1Generated", existing.getAreaMap1Generated(), incoming.getAreaMap1Generated(), incoming::setAreaMap1Generated);
        reverted += enforceUnlessAllowed(allowed, "villagesDraftMapPublished", existing.getVillagesDraftMapPublished(), incoming.getVillagesDraftMapPublished(), incoming::setVillagesDraftMapPublished);
        reverted += enforceDoubleUnlessAllowed(allowed, "areaDraftMapPublished", existing.getAreaDraftMapPublished(), incoming.getAreaDraftMapPublished(), incoming::setAreaDraftMapPublished);
        reverted += enforceUnlessAllowed(allowed, "villagesFinalPromulgationDone", existing.getVillagesFinalPromulgationDone(), incoming.getVillagesFinalPromulgationDone(), incoming::setVillagesFinalPromulgationDone);
        reverted += enforceDoubleUnlessAllowed(allowed, "areaFinalPromulgationDone", existing.getAreaFinalPromulgationDone(), incoming.getAreaFinalPromulgationDone(), incoming::setAreaFinalPromulgationDone);
        reverted += enforceUnlessAllowed(allowed, "villagesSurveySanctionNotStarted", existing.getVillagesSurveySanctionNotStarted(), incoming.getVillagesSurveySanctionNotStarted(), incoming::setVillagesSurveySanctionNotStarted);
        reverted += enforceDoubleUnlessAllowed(allowed, "areaSurveySanctionNotStarted", existing.getAreaSurveySanctionNotStarted(), incoming.getAreaSurveySanctionNotStarted(), incoming::setAreaSurveySanctionNotStarted);
        reverted += enforceUnlessAllowed(allowed, "totalRevenueCourts", existing.getTotalRevenueCourts(), incoming.getTotalRevenueCourts(), incoming::setTotalRevenueCourts);
        reverted += enforceUnlessAllowed(allowed, "revenueCourtsComputerized", existing.getRevenueCourtsComputerized(), incoming.getRevenueCourtsComputerized(), incoming::setRevenueCourtsComputerized);
        reverted += enforceUnlessAllowed(allowed, "villagesWithRoRLinkedAadhaar", existing.getVillagesWithRoRLinkedAadhaar(), incoming.getVillagesWithRoRLinkedAadhaar(), incoming::setVillagesWithRoRLinkedAadhaar);
        reverted += enforceUnlessAllowed(allowed, "villagesWith100PercentRoRLinkedAadhaar", existing.getVillagesWith100PercentRoRLinkedAadhaar(), incoming.getVillagesWith100PercentRoRLinkedAadhaar(), incoming::setVillagesWith100PercentRoRLinkedAadhaar);
        reverted += enforceUnlessAllowed(allowed, "rorLinkedWithAadhaar", existing.getRorLinkedWithAadhaar(), incoming.getRorLinkedWithAadhaar(), incoming::setRorLinkedWithAadhaar);
        reverted += enforceUnlessAllowed(allowed, "rorLinkedWithMobileNumber", existing.getRorLinkedWithMobileNumber(), incoming.getRorLinkedWithMobileNumber(), incoming::setRorLinkedWithMobileNumber);
        reverted += enforceUnlessAllowed(allowed, "rorLinkedWithAddress", existing.getRorLinkedWithAddress(), incoming.getRorLinkedWithAddress(), incoming::setRorLinkedWithAddress);
        reverted += enforceUnlessAllowed(allowed, "landOwnersAadhar", existing.getLandOwnersAadhar(), incoming.getLandOwnersAadhar(), incoming::setLandOwnersAadhar);
        reverted += enforceUnlessAllowed(allowed, "landOwnersLinkedWithMobile", existing.getLandOwnersLinkedWithMobile(), incoming.getLandOwnersLinkedWithMobile(), incoming::setLandOwnersLinkedWithMobile);
        reverted += enforceUnlessAllowed(allowed, "landOwnersLinkedWithAddress", existing.getLandOwnersLinkedWithAddress(), incoming.getLandOwnersLinkedWithAddress(), incoming::setLandOwnersLinkedWithAddress);
        reverted += enforceUnlessAllowed(allowed, "legacyTotalPages", existing.getLegacyTotalPages(), incoming.getLegacyTotalPages(), incoming::setLegacyTotalPages);
        reverted += enforceUnlessAllowed(allowed, "legacyDigitisedStateFundsPages", existing.getLegacyDigitisedStateFundsPages(), incoming.getLegacyDigitisedStateFundsPages(), incoming::setLegacyDigitisedStateFundsPages);
        reverted += enforceUnlessAllowed(allowed, "legacyDigitisedDilrmpFundsPages", existing.getLegacyDigitisedDilrmpFundsPages(), incoming.getLegacyDigitisedDilrmpFundsPages(), incoming::setLegacyDigitisedDilrmpFundsPages);
        reverted += enforceUnlessAllowed(allowed, "legacyTotalDigitisedPages", existing.getLegacyTotalDigitisedPages(), incoming.getLegacyTotalDigitisedPages(), incoming::setLegacyTotalDigitisedPages);
        reverted += enforceUnlessAllowed(allowed, "revenueLegacyTotalPages", existing.getRevenueLegacyTotalPages(), incoming.getRevenueLegacyTotalPages(), incoming::setRevenueLegacyTotalPages);
        reverted += enforceUnlessAllowed(allowed, "revenueLegacyDigitisedStateFundsPages", existing.getRevenueLegacyDigitisedStateFundsPages(), incoming.getRevenueLegacyDigitisedStateFundsPages(), incoming::setRevenueLegacyDigitisedStateFundsPages);
        reverted += enforceUnlessAllowed(allowed, "revenueLegacyDigitisedDilrmpFundsPages", existing.getRevenueLegacyDigitisedDilrmpFundsPages(), incoming.getRevenueLegacyDigitisedDilrmpFundsPages(), incoming::setRevenueLegacyDigitisedDilrmpFundsPages);
        reverted += enforceUnlessAllowed(allowed, "totalSRO", existing.getTotalSRO(), incoming.getTotalSRO(), incoming::setTotalSRO);
        reverted += enforceUnlessAllowed(allowed, "sroComputerized", existing.getSroComputerized(), incoming.getSroComputerized(), incoming::setSroComputerized);
        reverted += enforceUnlessAllowed(allowed, "srosModernisedStateFunds", existing.getSrosModernisedStateFunds(), incoming.getSrosModernisedStateFunds(), incoming::setSrosModernisedStateFunds);
        reverted += enforceUnlessAllowed(allowed, "srosModernisedDilrmpFunds", existing.getSrosModernisedDilrmpFunds(), incoming.getSrosModernisedDilrmpFunds(), incoming::setSrosModernisedDilrmpFunds);
        return reverted;
    }

    private static int enforceUnlessAllowed(Set<String> allowed, String propertyName,
                                            Integer existingValue, Integer incomingValue, Consumer<Integer> setter) {
        if (allowed.contains(propertyName)) {
            return 0;
        }
        return enforceInteger(existingValue, incomingValue, setter);
    }

    private static int enforceDoubleUnlessAllowed(Set<String> allowed, String propertyName,
                                                  Double existingValue, Double incomingValue, Consumer<Double> setter) {
        if (allowed.contains(propertyName)) {
            return 0;
        }
        return enforceDouble(existingValue, incomingValue, setter);
    }

    private static int enforceInteger(Integer existingValue, Integer incomingValue, Consumer<Integer> setter) {
        int existing = existingValue == null ? 0 : existingValue;
        int incoming = incomingValue == null ? 0 : incomingValue;
        if (incoming < existing) {
            setter.accept(existingValue == null ? 0 : existingValue);
            return 1;
        }
        return 0;
    }

    private static int enforceDouble(Double existingValue, Double incomingValue, Consumer<Double> setter) {
        double existing = existingValue == null ? 0.0 : existingValue;
        double incoming = incomingValue == null ? 0.0 : incomingValue;
        if (incoming < existing) {
            setter.accept(existingValue == null ? 0.0 : existingValue);
            return 1;
        }
        return 0;
    }
}
