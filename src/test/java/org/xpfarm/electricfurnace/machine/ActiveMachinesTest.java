package org.xpfarm.electricfurnace.machine;

import org.junit.jupiter.api.Test;
import org.xpfarm.electricfurnace.machine.MachineTicker.Outcome;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveMachinesTest {

    @Test
    void noLiveMachines_neverDue_evenOnReconcileTicks() {
        ActiveMachines<String> active = new ActiveMachines<>(5);
        for (int i = 0; i < 20; i++) {
            assertSame(List.of(), active.due(Set.of()));
        }
    }

    @Test
    void noLiveMachines_dropsStaleAwakeEntries() {
        ActiveMachines<String> active = new ActiveMachines<>(5);
        active.wake("a");
        active.due(Set.of());
        assertEquals(0, active.awakeCount());
    }

    @Test
    void allAsleep_nothingDueBetweenReconcilePasses() {
        ActiveMachines<String> active = new ActiveMachines<>(5);
        Set<String> live = Set.of("a", "b");
        for (int tick = 1; tick <= 4; tick++) {
            assertTrue(active.due(live).isEmpty(), "tick " + tick);
        }
        assertEquals(Set.of("a", "b"), Set.copyOf(active.due(live)), "reconcile tick visits all");
    }

    @Test
    void awakeMachinesAreDueEveryTick_andOnlyThose() {
        ActiveMachines<String> active = new ActiveMachines<>(100);
        active.wake("a");
        assertEquals(List.of("a"), active.due(Set.of("a", "b")));
        assertEquals(List.of("a"), active.due(Set.of("a", "b")));
        active.sleep("a");
        assertTrue(active.due(Set.of("a", "b")).isEmpty());
    }

    @Test
    void stalledUnviewedMachinesSleep() {
        for (Outcome outcome : List.of(Outcome.STALLED_NO_POWER, Outcome.STALLED_NO_RECIPE,
                Outcome.STALLED_OUTPUT_BLOCKED, Outcome.STALLED_NO_FUEL)) {
            assertFalse(ActiveMachines.staysAwake(outcome, false), outcome.name());
        }
        assertFalse(ActiveMachines.staysAwake(null, false));
    }

    @Test
    void runningOrViewedMachinesStayAwake() {
        assertTrue(ActiveMachines.staysAwake(Outcome.ADVANCED, false));
        assertTrue(ActiveMachines.staysAwake(Outcome.COMPLETED, false));
        assertTrue(ActiveMachines.staysAwake(Outcome.STALLED_NO_FUEL, true));
        assertTrue(ActiveMachines.staysAwake(null, true));
    }

    @Test
    void rejectsNonPositiveCadence() {
        assertThrows(IllegalArgumentException.class, () -> new ActiveMachines<String>(0));
    }
}
