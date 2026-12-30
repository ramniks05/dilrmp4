package in.gov.dilrmp.services.DataEntryForm;

import in.gov.dilrmp.models.administrativeBoundry.District;
import in.gov.dilrmp.models.dataEntryModel.DistrictMISDataEntry;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.DistrictMISDataEntryRepository;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.DolrDistrictMisDataEntryRepository;

import in.gov.dilrmp.services.administrativeBoundry.DistrictService;
import in.gov.dilrmp.utils.DateUtils;
import in.gov.dilrmp.utils.DistrictMISIncreaseOnlyEnforcer;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DistrictMISDataEntryService {
    @Autowired
    private DistrictMISDataEntryRepository repository;
    @Autowired
    LoogedInUserUtility loggedInUserUtility;
    @Autowired
    DistrictService districtService;

    @Autowired
    DistrictMISDataEntryPermissionService permissionService;
    @Autowired
    DolrDistrictMisDataEntryRepository dolrDistrictMisDataEntryRepository;

    Logger logger = LoggerFactory.getLogger(DistrictMISDataEntryService.class);


    public String save(DistrictMISDataEntry entry) {
        try {
            // Ensure the district is properly assigned based on the user's role
            if (loggedInUserUtility.hasRole("ROLE_DISTRICT")) {
                // For district users, set the district from the logged-in user's district
                District userDistrict = districtService.findDistrictByUserID(loggedInUserUtility.getLoggedinUser().getUserID());
                if (userDistrict == null) {
                    throw new IllegalArgumentException("District could not be determined for the logged-in user.");
                }
                entry.setDistrict(userDistrict);  // Override the district in the form
            } else if (loggedInUserUtility.hasRole("ROLE_STATE")) {
                // For state users, ensure district is selected from the form
                if (entry.getDistrict() == null || entry.getDistrict().getId() == null) {
                    throw new IllegalArgumentException("District must be selected.");
                }
            }

            // Now that the district is set, proceed with saving the entry

            // Set the logged-in user
            District dtemp = districtService.findById(entry.getDistrict().getId())
                    .orElseThrow(() -> new IllegalArgumentException("District not found with ID: " + entry.getDistrict().getId()));
            entry.setState(dtemp.getState());
            entry.setUser(loggedInUserUtility.getLoggedinUser().getUser());

            // Set update date (always set)
            entry.setUpdateOnDate(DateUtils.getCurrentLocalDateTime());

            DistrictMISDataEntry existingEntry = entry.getId() != null
                    ? repository.findById(entry.getId()).orElse(null)
                    : repository.findByDistrictId(entry.getDistrict().getId());

            // Set creation date if new entry (id is null)
            if (entry.getId() == null) {
                entry.setCreatedOnDate(DateUtils.getCurrentLocalDateTime());
            } else if (existingEntry != null) {
                entry.setCreatedOnDate(existingEntry.getCreatedOnDate());
            }

            // Manage versioning
            entry.setVersion(entry.getVersion() != null ? entry.getVersion() + 1 : 0);

            // Handle the maps update period date if provided
            if (entry.getMapsUpdatePeriodDate() != null && !entry.getMapsUpdatePeriodDate().equals("")) {
                entry.setMapsUpdatePeriod(DateUtils.parseDate(entry.getMapsUpdatePeriodDate()));
            }

            String sroError = sroModernizationError(entry.getTotalSRO(), entry.getSroComputerized(),
                    entry.getSrosModernisedStateFunds(), entry.getSrosModernisedDilrmpFunds());
            if (sroError != null) {
                return sroError;
            }

            String mutationVillageError = mutationVillageCountError(entry);
            if (mutationVillageError != null) {
                return mutationVillageError;
            }
            String asOnDateVillageError = asOnDateVillageCountError(entry);
            if (asOnDateVillageError != null) {
                return asOnDateVillageError;
            }
            String ownershipVillageSumError = ownershipVillageSumError(entry);
            if (ownershipVillageSumError != null) {
                return ownershipVillageSumError;
            }

            int revertedFields = DistrictMISIncreaseOnlyEnforcer.enforce(
                    entry, existingEntry, permissionService.getPermissionStatus(entry.getDistrict().getId()).getDecreaseAllowedFields());
            if (revertedFields > 0) {
                logger.info("Increase-only policy reverted {} field(s) for district ID: {}",
                        revertedFields, entry.getDistrict().getId());
            }

            // Save the entry to the repository
            repository.save(entry);
            logger.info("Successfully saved DistrictMISDataEntry with ID: {}", entry.getId());

        } catch (IllegalArgumentException e) {
            // Handle specific validation errors
            logger.error("Validation error: {}", e.getMessage());
            return "error-message";
        } catch (Exception e) {
            // Log the exception with an appropriate message
            logger.error("Error occurred while saving DistrictMISDataEntry: ", e);
            return "error-message";
        }
        return "success";
    }


    public DistrictMISDataEntry getDistrictData(Long districtId) {
        return repository.findByDistrictId(districtId);
    }

    /** DILRMP SRO sanction entered by DoLR for this district. Shown read-only on the modernization forms. */
    public int dolrSroSanctioned(Long districtId) {
        if (districtId == null || districtId <= 0) {
            return 0;
        }
        return dolrDistrictMisDataEntryRepository.findByDistrict_Id(districtId)
                .map(entry -> entry.getSrosDilrmpSanctioned() == null ? 0 : entry.getSrosDilrmpSanctioned())
                .orElse(0);
    }

    /**
     * IGR district-wise SRO Modernization entry: updates only the four SRO fields of the district record,
     * creating the record when the district has not saved District MIS data yet.
     *
     * @return null on success, otherwise the validation message
     */
    public String saveSroModernization(Long stateId, Long districtId, Integer totalSro, Integer computerized,
                                       Integer stateFunds, Integer dilrmpFunds) {
        District district = districtService.findById(districtId).orElse(null);
        if (district == null || district.getState() == null || !district.getState().getId().equals(stateId)) {
            return "Please select a district of your State.";
        }
        int total = totalSro == null ? 0 : totalSro;
        int a = computerized == null ? 0 : computerized;
        int b = stateFunds == null ? 0 : stateFunds;
        int d = dilrmpFunds == null ? 0 : dilrmpFunds;
        if (total < 0 || a < 0 || b < 0 || d < 0) {
            return "Values cannot be negative.";
        }
        String sroError = sroModernizationError(total, a, b, d);
        if (sroError != null) {
            return sroError;
        }

        DistrictMISDataEntry entry = repository.findByDistrictId(districtId);
        if (entry == null) {
            entry = new DistrictMISDataEntry();
            entry.setDistrict(district);
            entry.setState(district.getState());
            entry.setUser(loggedInUserUtility.getLoggedinUser().getUser());
            entry.setCreatedOnDate(DateUtils.getCurrentLocalDateTime());
            entry.setVersion(0);
        }
        entry.setTotalSRO(total);
        entry.setSroComputerized(a);
        entry.setSrosModernisedStateFunds(b);
        entry.setSrosModernisedDilrmpFunds(d);
        entry.setUpdateOnDate(DateUtils.getCurrentLocalDateTime());
        repository.save(entry);
        logger.info("IGR saved SRO Modernization for district ID: {}", districtId);
        return null;
    }

    /**
     * Question [18] accepts whole numbers only and cannot exceed total villages.
     * Unauthorized decreases are restored by the same increase-only rule used for [17].
     */
    private String mutationVillageCountError(DistrictMISDataEntry entry) {
        Integer incomingValue = entry.getVillagesUpdatedBasedOnMutation();
        if (incomingValue == null) {
            incomingValue = 0;
            entry.setVillagesUpdatedBasedOnMutation(0);
        }
        if (incomingValue < 0) {
            return "Question No. 18: Enter a whole number only. Alphabets, special characters and decimal values are not allowed.";
        }
        int totalVillages = entry.getTotalVillages() == null ? 0 : entry.getTotalVillages();
        if (incomingValue > totalVillages) {
            return "S.No. [18] must be equal to or lesser than S.No. [3].";
        }
        return null;
    }

    /**
     * Question [19] accepts whole numbers only and cannot exceed total villages.
     */
    private String asOnDateVillageCountError(DistrictMISDataEntry entry) {
        Integer incomingValue = entry.getVillagesUpdatedCurrentOwnershipAsOnDate();
        if (incomingValue == null) {
            incomingValue = 0;
            entry.setVillagesUpdatedCurrentOwnershipAsOnDate(0);
        }
        if (incomingValue < 0) {
            return "Question No. 19: Enter a whole number only. Alphabets, special characters and decimal values are not allowed.";
        }
        int totalVillages = entry.getTotalVillages() == null ? 0 : entry.getTotalVillages();
        if (incomingValue > totalVillages) {
            return "S.No. [19] must be equal to or lesser than S.No. [3].";
        }
        return null;
    }

    /** Question [18] and Question [19] together cannot exceed total villages. */
    private String ownershipVillageSumError(DistrictMISDataEntry entry) {
        int q18 = entry.getVillagesUpdatedBasedOnMutation() == null ? 0 : entry.getVillagesUpdatedBasedOnMutation();
        int q19 = entry.getVillagesUpdatedCurrentOwnershipAsOnDate() == null ? 0 : entry.getVillagesUpdatedCurrentOwnershipAsOnDate();
        int totalVillages = entry.getTotalVillages() == null ? 0 : entry.getTotalVillages();
        if (q18 + q19 > totalVillages) {
            return "The sum of Question [18] and Question [19] must not be greater than [3] Total Number of Villages.";
        }
        return null;
    }

    /** [2], [3] and [4] cannot be greater than [1] Total SROs. */
    private static String sroModernizationError(Integer totalSro, Integer computerized, Integer stateFunds, Integer dilrmpFunds) {
        int total = totalSro == null ? 0 : totalSro;
        int a = computerized == null ? 0 : computerized;
        int b = stateFunds == null ? 0 : stateFunds;
        int d = dilrmpFunds == null ? 0 : dilrmpFunds;
        if (a > total || b > total || d > total) {
            return "S.No. [2], [3] and [4] must be equal to or less than S.No. [1] (Total number of SROs).";
        }
        return null;
    }

    public boolean isDecreaseAllowed(Long districtId) {
        return permissionService.isDecreaseAllowed(districtId);
    }

}
