package com.Chagui68.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TownyWorldPolicyTest {

    @Test
    @DisplayName("Every Towny world name is recognised, whatever its case")
    void townyWorldsAreRecognised() {
        assertTrue(MscWorldPolicy.isTownyWorldName("towny_world"));
        assertTrue(MscWorldPolicy.isTownyWorldName("towny_world_nether"));
        assertTrue(MscWorldPolicy.isTownyWorldName("towny_world_the_end"));
        assertTrue(MscWorldPolicy.isTownyWorldName("towny_dev"));
        assertTrue(MscWorldPolicy.isTownyWorldName("Towny_World"));
    }

    @Test
    @DisplayName("Other worlds are not mistaken for Towny")
    void otherWorldsAreNot() {
        assertFalse(MscWorldPolicy.isTownyWorldName("world"));
        assertFalse(MscWorldPolicy.isTownyWorldName("clasico"));
        assertFalse(MscWorldPolicy.isTownyWorldName("my_towny_world"));
        assertFalse(MscWorldPolicy.isTownyWorldName(null));
    }
}
