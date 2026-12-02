package in.gov.dilrmp.services.DataEntryForm;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.DistrictMISDataEntryRepository;
import in.gov.dilrmp.repositories.DistrictMISDataEntryForm.StateMISDataEntryRepository;
import in.gov.dilrmp.utils.DateUtils;
import in.gov.dilrmp.utils.StateMISIncreaseOnlyEnforcer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import in.gov.dilrmp.models.administrativeBoundry.State;
import in.gov.dilrmp.models.dataEntryModel.StateMISDataEntry;
import in.gov.dilrmp.repositories.administrativeBoundry.StateRepositry;
import in.gov.dilrmp.utils.LoogedInUserUtility;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionSystemException;

import java.time.LocalDate;
import java.util.Optional;

@Service
public class StateMISDataEntryService {

    @Autowired
    StateMISDataEntryRepository stateMISDataEntryRepository;

    @Autowired
    DistrictMISDataEntryRepository districtMISDataEntryRepository;
    @Autowired
    LoogedInUserUtility loogedInUserUtility;
    @Autowired
    StateRepositry stateRepositry;
    @Autowired
    StateIgrMisDataEntryPermissionService permissionService;


    @Transactional
    public String save(StateMISDataEntry stateMISDataEntry) {
        Logger logger = LoggerFactory.getLogger(StateMISDataEntryService.class);

        try {
            Long stateId = loogedInUserUtility.getLoggedinUser().getBoundry().getId();
            Optional<State> optionalState = stateRepositry.findById(stateId);

            if (!optionalState.isPresent()) {
                throw new IllegalStateException("State not found for ID: " + stateId);
            }

            State state = optionalState.get();
            stateMISDataEntry.setState(state);
            stateMISDataEntry.setUser(loogedInUserUtility.getLoggedinUser().getUser());

            // The logged-in state user's own state is the only record that may be updated.
            StateMISDataEntry existingRecord = stateMISDataEntryRepository.findByState_Id(state.getId());

            if (existingRecord != null && stateMISDataEntry.getId() == null) {
                throw new IllegalStateException("An entry already exists for this state and user.");
            }
            if (existingRecord != null && stateMISDataEntry.getId() != null
                    && !existingRecord.getId().equals(stateMISDataEntry.getId())) {
                throw new IllegalStateException("State MIS entry does not belong to the logged-in user's state.");
            }

            // Handle new or existing records
            if (stateMISDataEntry.getId() == null) {
                stateMISDataEntry.setDataSourceType(1);
                stateMISDataEntry.setVersion(0);
                stateMISDataEntry.setCreatedOnDate(LocalDate.now());
                stateMISDataEntry.setUpdateOnDate(LocalDate.now());
            } else {
                if (stateMISDataEntry.getCreatedOnDate() == null) {
                    stateMISDataEntry.setCreatedOnDate(LocalDate.now());
                }
                if (stateMISDataEntry.getDataSourceType() == null) {
                    stateMISDataEntry.setDataSourceType(1);
                }
                stateMISDataEntry.setVersion(stateMISDataEntry.getVersion() + 1);
                stateMISDataEntry.setUpdateOnDate(LocalDate.now());
            }

            boolean allowDecrease = permissionService.isStateMisDecreaseAllowed(state.getId());
            int revertedFields = StateMISIncreaseOnlyEnforcer.enforce(stateMISDataEntry, existingRecord, allowDecrease);
            if (revertedFields > 0) {
                logger.info("Increase-only policy kept {} State MIS field(s) unchanged for state ID: {}",
                        revertedFields, state.getId());
            }

            // Save the entity
            stateMISDataEntryRepository.save(stateMISDataEntry);
            logger.info("StateMISDataEntry with ID {} saved successfully.", stateMISDataEntry.getId());
            if (revertedFields > 0) {
                return "success-increase-only";
            }

        } catch (DataAccessException e) {
            logger.error("Data access error while saving StateMISDataEntry.", e);
            return "error-message";
        } catch (TransactionSystemException e) {
            logger.error("Transaction system error while saving StateMISDataEntry.", e);
            return "error-message";
        } catch (IllegalStateException e) {
            logger.error("Illegal state encountered while saving StateMISDataEntry: {}", e.getMessage());
            return "error-message";
        } catch (Exception e) {
            logger.error("Unexpected error while saving StateMISDataEntry.", e);
            return "error-message";
        }

        return "success";
    }



    public StateMISDataEntry getStateMISDataEntryByStateId(Long stateID) {
        StateMISDataEntry stateMISDataEntry=stateMISDataEntryRepository.findByState_Id(stateID);
        if(stateMISDataEntry != null && stateMISDataEntry.getCreatedOnDate()!=null){
            stateMISDataEntry.setCreated_date(DateUtils.formatLocalDateToString(stateMISDataEntry.getCreatedOnDate()));
        }
      return stateMISDataEntry;
    }



    
}
