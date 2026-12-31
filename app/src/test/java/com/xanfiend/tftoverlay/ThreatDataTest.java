package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

/** Set 19 guard: positioning roles / threat tags were cleared with the roster
 *  switch (no verified Set 19 role table yet) — helpers must stay safe and the
 *  UI must know the role table is absent. */
public class ThreatDataTest {

    @Test public void rolesAreGuardedEmptyForSet19(){
        assertFalse(ThreatData.hasVerifiedRoles());
        assertTrue(ThreatData.names().isEmpty());
    }

    @Test public void roleIsAlwaysOneOfThree(){
        Set<String> valid = new HashSet<>(Arrays.asList(
            ThreatData.FRONT, ThreatData.BACK, ThreatData.FLANK));
        // every champ on the live Set 19 roster (incl. 7-cost and both Akalis)
        // resolves to a real placement role, never null/empty, and never crashes
        for(int c = 1; c < SetData.CHAMPS.length; c++)
            for(String champ : SetData.CHAMPS[c])
                assertTrue(champ + " has no valid role", valid.contains(ThreatData.roleOf(champ)));
        // even an unknown name falls back to a real role, never null/empty
        assertTrue(valid.contains(ThreatData.roleOf("__unknown__")));
    }

    @Test public void archetypeTagsAreClearedNotStale(){
        for(int c = 1; c < SetData.CHAMPS.length; c++){
            for(String champ : SetData.CHAMPS[c]){
                assertFalse(ThreatData.isHook(champ));
                assertFalse(ThreatData.isAoe(champ));
            }
        }
        assertFalse(ThreatData.isAoe("Morgana"));   // stale Set 18 tag gone
        assertFalse(ThreatData.isHook("Leona"));
    }

    @Test public void damageTypeIsEmptyWithoutVerifiedTable(){
        for(String champ : new String[]{"Leona","Khazix","Ahri","__x__"}){
            assertEquals("", ThreatData.damageType(champ));
        }
    }
}
