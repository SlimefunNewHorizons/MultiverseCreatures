package com.Chagui68.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtectionGuardTest {

    @Test
    @DisplayName("A spawn inside a protection is blocked when the rule is on")
    void blocksInsideProtection() {
        assertTrue(ProtectionGuard.blocks(true, () -> true));
    }

    @Test
    @DisplayName("Outside any protection the spawn goes ahead")
    void allowsOutsideProtection() {
        assertFalse(ProtectionGuard.blocks(true, () -> false));
    }

    @Test
    @DisplayName("With the rule off nothing is blocked and no region lookup runs")
    void ruleOffSkipsLookup() {
        AtomicInteger lookups = new AtomicInteger();
        assertFalse(ProtectionGuard.blocks(false, () -> {
            lookups.incrementAndGet();
            return true;
        }));
        assertEquals(0, lookups.get());
    }
}
