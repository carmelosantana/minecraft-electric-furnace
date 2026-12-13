/*
 * ElectricFurnace - a redstone-powered smelter that recycles metal gear into ingots.
 * Copyright (C) 2026 Carmelo Santana
 *
 * This program is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Affero General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later version.
 * See the LICENSE file at the project root for the full license text.
 */
package org.xpfarm.electricfurnace.machine;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which machines the ticker visits this tick.
 *
 * <p>A machine that stalled (no power, no recipe, blocked output, no fuel) cannot make
 * progress until something outside the ticker changes: a viewer edits its inventory, a
 * redstone signal changes, or its chunk loads. Ticking it twenty times a second just
 * re-confirms the stall. So a stalled, unviewed machine is put to sleep and only woken by
 * those events (see {@link MachineStore#wake}), plus a slow reconciliation pass every
 * {@code reconcileEveryTicks} that visits every live machine as a backstop for changes no
 * event reports (a redstone block placed next to the machine, a config reload).
 *
 * <p>No {@code org.bukkit} type: the scheduling rule is unit tested as plain logic.
 *
 * @param <K> the machine key ({@code Block} at runtime)
 */
public final class ActiveMachines<K> {

    /** Default reconciliation cadence: once a second. */
    public static final int DEFAULT_RECONCILE_EVERY_TICKS = 20;

    private final Set<K> awake = ConcurrentHashMap.newKeySet();
    private final int reconcileEveryTicks;
    private long tick;

    public ActiveMachines(int reconcileEveryTicks) {
        if (reconcileEveryTicks < 1) {
            throw new IllegalArgumentException("reconcileEveryTicks must be >= 1");
        }
        this.reconcileEveryTicks = reconcileEveryTicks;
    }

    /** Marks a machine as needing a visit on the next tick. */
    public void wake(K key) {
        awake.add(Objects.requireNonNull(key, "key"));
    }

    /** Drops a machine from the awake set (it stalled, or left memory). */
    public void sleep(K key) {
        awake.remove(key);
    }

    /** Whether a machine is currently awake. */
    public boolean isAwake(K key) {
        return awake.contains(key);
    }

    /** How many machines are awake. */
    public int awakeCount() {
        return awake.size();
    }

    /**
     * Advances the tick counter and returns the machines to visit this tick.
     *
     * <p>Returns the shared empty list -- no allocation -- when there are no live
     * machines, or when nothing is awake and this is not a reconciliation tick. That is
     * the idle server's whole cost.
     *
     * @param live every machine currently in memory
     */
    public List<K> due(Collection<K> live) {
        tick++;
        if (live.isEmpty()) {
            if (!awake.isEmpty()) {
                awake.clear();
            }
            return List.of();
        }
        if (tick % reconcileEveryTicks == 0) {
            return List.copyOf(live);
        }
        if (awake.isEmpty()) {
            return List.of();
        }
        return List.copyOf(awake);
    }

    /**
     * Whether a machine should stay awake after a tick with this outcome.
     *
     * <p>Advancing or completing machines stay awake. A machine somebody is viewing
     * stays awake too: its inventory can change on any tick and its status indicator
     * needs repainting. Every other stall sleeps until an event or the reconciliation
     * pass wakes it. {@code null} means the machine was not ticked (chunk not loaded).
     */
    public static boolean staysAwake(MachineTicker.Outcome outcome, boolean viewed) {
        if (viewed) {
            return true;
        }
        if (outcome == null) {
            return false;
        }
        return outcome == MachineTicker.Outcome.ADVANCED || outcome == MachineTicker.Outcome.COMPLETED;
    }
}
