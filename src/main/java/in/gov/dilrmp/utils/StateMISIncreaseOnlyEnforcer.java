package in.gov.dilrmp.utils;

import in.gov.dilrmp.models.dataEntryModel.StateMISDataEntry;

import java.util.function.Consumer;

/**
 * Keeps State MIS questions [14] and [15] from decreasing unless decrease permission is granted.
 */
public final class StateMISIncreaseOnlyEnforcer {

    private StateMISIncreaseOnlyEnforcer() {
    }

    public static int enforce(StateMISDataEntry incoming, StateMISDataEntry existing, boolean allowDecrease) {
        if (allowDecrease || existing == null || incoming == null) {
            return 0;
        }
        int reverted = 0;
        reverted += enforceInteger(existing.getTotalRevenueCourts(), incoming.getTotalRevenueCourts(),
                incoming::setTotalRevenueCourts);
        reverted += enforceInteger(existing.getComputerizedRevenueCourts(), incoming.getComputerizedRevenueCourts(),
                incoming::setComputerizedRevenueCourts);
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
