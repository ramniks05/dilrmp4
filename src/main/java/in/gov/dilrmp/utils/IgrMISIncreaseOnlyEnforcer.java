package in.gov.dilrmp.utils;

import in.gov.dilrmp.models.dataEntryModel.StateRegistrationSystem;

import java.util.function.Consumer;

/**
 * Keeps IGR MIS SRO counts from decreasing unless decrease permission is granted.
 * Fields: number of SROs in the state, SROs using online registration, and SROs integrated with land records.
 */
public final class IgrMISIncreaseOnlyEnforcer {

    private IgrMISIncreaseOnlyEnforcer() {
    }

    public static int enforce(StateRegistrationSystem incoming, StateRegistrationSystem existing, boolean allowDecrease) {
        if (allowDecrease || existing == null || incoming == null) {
            return 0;
        }
        int reverted = 0;
        reverted += enforceInteger(existing.getNumberOfSROsInState(), incoming.getNumberOfSROsInState(),
                incoming::setNumberOfSROsInState);
        reverted += enforceInteger(existing.getNumberOfSROsUsingOnlineRegistration(),
                incoming.getNumberOfSROsUsingOnlineRegistration(),
                incoming::setNumberOfSROsUsingOnlineRegistration);
        reverted += enforceInteger(existing.getNumberOfSROsIntegratedWithLandRecords(),
                incoming.getNumberOfSROsIntegratedWithLandRecords(),
                incoming::setNumberOfSROsIntegratedWithLandRecords);
        return reverted;
    }

    private static int enforceInteger(Integer existingValue, Integer incomingValue, Consumer<Integer> setter) {
        int existing = existingValue == null ? 0 : existingValue;
        int incoming = incomingValue == null ? 0 : incomingValue;
        if (incoming < existing) {
            setter.accept(existing);
            return 1;
        }
        return 0;
    }
}
