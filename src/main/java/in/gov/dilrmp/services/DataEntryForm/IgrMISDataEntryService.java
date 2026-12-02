package in.gov.dilrmp.services.DataEntryForm;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dataEntryModel.StateRegistrationSystem;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.IgrMISDataEntryRepository;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import in.gov.dilrmp.utils.DateUtils;
import in.gov.dilrmp.utils.IgrMISIncreaseOnlyEnforcer;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionSystemException;

import java.time.LocalDate;
import java.util.Optional;


@Service
public class IgrMISDataEntryService {

    @Autowired
    IgrMISDataEntryRepository igrMISDataEntryRepository;
    @Autowired
    LoogedInUserUtility loogedInUserUtility;
    @Autowired
    StateRepositry stateRepositry;
    @Autowired
    StateIgrMisDataEntryPermissionService permissionService;


    /**
     * State login uses the user's state. IGR login uses the IGR user's state.
     * The form value is never trusted for this id.
     */
    public Long resolveLoggedInStateId() {
        if (loogedInUserUtility.getLoggedinUser() == null) {
            return null;
        }
        if (loogedInUserUtility.hasRole("ROLE_IGR")
                && loogedInUserUtility.getLoggedinUser().getIgr() != null
                && loogedInUserUtility.getLoggedinUser().getIgr().getState() != null) {
            return loogedInUserUtility.getLoggedinUser().getIgr().getState().getId();
        }
        if (loogedInUserUtility.getLoggedinUser().getBoundry() != null) {
            return loogedInUserUtility.getLoggedinUser().getBoundry().getId();
        }
        if (loogedInUserUtility.getLoggedinUser().getIgr() != null
                && loogedInUserUtility.getLoggedinUser().getIgr().getState() != null) {
            return loogedInUserUtility.getLoggedinUser().getIgr().getState().getId();
        }
        return null;
    }

    @Transactional
    public String save(StateRegistrationSystem stateRegistrationSystem) {
        Logger logger = LoggerFactory.getLogger(StateMISDataEntryService.class);

        try {
            Long stateId = resolveLoggedInStateId();

            // If no stateId is found, throw an exception
            if (stateId == null) {
                throw new IllegalStateException("No state ID found for the logged-in user.");
            }

            Long finalStateId = stateId;
            State state = stateRepositry.findById(stateId)
                    .orElseThrow(() -> new IllegalStateException("State not found for ID: " + finalStateId));

            // Check if a record already exists for this state. The state id comes from the login, not the form.
            Optional<StateRegistrationSystem> existingRecord = igrMISDataEntryRepository.findByStateId(stateId);
            if (existingRecord.isPresent() && stateRegistrationSystem.getId() == null) {
                throw new IllegalStateException("Duplicate entry: StateRegistrationSystem already exists for state ID: " + stateId);
            }
            if (existingRecord.isPresent() && stateRegistrationSystem.getId() != null
                    && !existingRecord.get().getId().equals(stateRegistrationSystem.getId())) {
                throw new IllegalStateException("IGR MIS entry does not belong to the logged-in user's state.");
            }

            stateRegistrationSystem.setState(state);
            stateRegistrationSystem.setUser(loogedInUserUtility.getLoggedinUser().getUser());

            // Handling new and existing stateRegistrationSystem records
            if (stateRegistrationSystem.getId() == null) {
                stateRegistrationSystem.setDataSourceType(1);
                stateRegistrationSystem.setVersion(0);
                stateRegistrationSystem.setCreatedOnDate(LocalDate.now());
                stateRegistrationSystem.setUpdateOnDate(LocalDate.now());
            } else {
                if (stateRegistrationSystem.getCreatedOnDate() == null) {
                    stateRegistrationSystem.setCreatedOnDate(LocalDate.now());
                }
                if (stateRegistrationSystem.getDataSourceType() == null) {
                    stateRegistrationSystem.setDataSourceType(1);
                }
                stateRegistrationSystem.setVersion(stateRegistrationSystem.getVersion() + 1);
                stateRegistrationSystem.setUpdateOnDate(LocalDate.now());
            }

            // Handle date parsing for legacy records
            if (stateRegistrationSystem.getLegacyRecordsAvailableFromYearSRODate() != null) {
                stateRegistrationSystem.setLegacyRecordsAvailableFromYearSRO(
                        DateUtils.parseDate(stateRegistrationSystem.getLegacyRecordsAvailableFromYearSRODate()));
            }
            if (stateRegistrationSystem.getLegacyRecordsAvailableFromYearPublicDate() != null) {
                stateRegistrationSystem.setLegacyRecordsAvailableFromYearPublic(
                        DateUtils.parseDate(stateRegistrationSystem.getLegacyRecordsAvailableFromYearPublicDate()));
            }

            Integer srosIntegrated = stateRegistrationSystem.getNumberOfSROsIntegratedWithLandRecords();
            if (srosIntegrated == null || srosIntegrated < 0) {
                stateRegistrationSystem.setNumberOfSROsIntegratedWithLandRecords(0);
            }

            boolean allowDecrease = permissionService.isIgrMisDecreaseAllowed(stateId);
            int revertedFields = IgrMISIncreaseOnlyEnforcer.enforce(
                    stateRegistrationSystem, existingRecord.orElse(null), allowDecrease);
            if (revertedFields > 0) {
                logger.info("Increase-only policy kept {} IGR MIS field(s) unchanged for state ID: {}",
                        revertedFields, stateId);
            }

            // Save the entity
            igrMISDataEntryRepository.save(stateRegistrationSystem);
            logger.info("StateRegistrationSystem with ID {} saved successfully.", stateRegistrationSystem.getId());
            if (revertedFields > 0) {
                return "success-increase-only";
            }

        } catch (DataAccessException e) {
            logger.error("Data access error while saving StateRegistrationSystem.", e);
            return "error-message";
        } catch (TransactionSystemException e) {
            logger.error("Transaction system error while saving StateRegistrationSystem.", e);
            return "error-message";
        } catch (IllegalStateException e) {
            logger.error("Illegal state encountered while saving StateRegistrationSystem: {}", e.getMessage());
            return "error-message";
        } catch (Exception e) {
            logger.error("Unexpected error while saving StateRegistrationSystem.", e);
            return "error-message";
        }
        return "success";
    }

    public StateRegistrationSystem getStateRegistrationSystemByStateId(Long stateID) {
        StateRegistrationSystem stateRegistrationSystem = igrMISDataEntryRepository.findByState_Id(stateID);

        // If no record is found, create a new instance to avoid NullPointerException
        if (stateRegistrationSystem == null) {
            stateRegistrationSystem = new StateRegistrationSystem();
        }

        // Format legacy records dates if they are not null
        if (stateRegistrationSystem.getLegacyRecordsAvailableFromYearSRO() != null) {
            stateRegistrationSystem.setLegacyRecordsAvailableFromYearSRODate(
                    DateUtils.formatDate(stateRegistrationSystem.getLegacyRecordsAvailableFromYearSRO())
            );
        }

        if (stateRegistrationSystem.getLegacyRecordsAvailableFromYearPublic() != null) {
            stateRegistrationSystem.setLegacyRecordsAvailableFromYearPublicDate(
                    DateUtils.formatDate(stateRegistrationSystem.getLegacyRecordsAvailableFromYearPublic())
            );
        }

        return stateRegistrationSystem;
    }
}
