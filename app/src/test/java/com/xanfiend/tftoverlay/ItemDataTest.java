package com.xanfiend.tftoverlay;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

/** Item combine matrix + the Phase-2 item-property tags. Pure. */
public class ItemDataTest {

    @Test public void combosAreSymmetric(){
        for(int i=1;i<ItemData.COMBOS.length;i++)
            for(int j=1;j<ItemData.COMBOS.length;j++)
                assertEquals("COMBOS["+i+"]["+j+"] must equal ["+j+"]["+i+"]",
                    ItemData.COMBOS[i][j], ItemData.COMBOS[j][i]);
    }

    @Test public void knownCombines(){
        assertEquals("Deathblade", ItemData.COMBOS[1][1]);      // BF + BF
        assertEquals("Infinity Edge", ItemData.COMBOS[1][6]);   // BF + Gloves
        assertEquals("Red Buff", ItemData.COMBOS[5][5]);        // Bow + Bow
        assertEquals("Thief's Gloves", ItemData.COMBOS[6][6]);  // Gloves + Gloves
        assertEquals("Dragon's Claw", ItemData.COMBOS[9][9]);   // Negatron + Negatron
    }

    @Test public void fullItemsDistinctNonEmpty(){
        List<String> items = ItemData.fullItems();
        assertFalse(items.isEmpty());
        assertEquals("fullItems must be de-duplicated",
            items.size(), new java.util.HashSet<>(items).size());
        assertTrue(items.contains("Infinity Edge"));
    }

    @Test public void everyPairMakesItsOwnItem(){
        // 10 components make 55 pairs, and no two pairs make the same item
        assertEquals(55, ItemData.fullItems().size());
        for(int i=1;i<=10;i++) for(int j=1;j<=10;j++) assertNotNull(i+"+"+j, ItemData.COMBOS[i][j]);
    }

    @Test public void koreanNamesCoverEveryItemAndComponent(){
        java.util.Locale before=java.util.Locale.getDefault();
        try{
            java.util.Locale.setDefault(java.util.Locale.KOREA);
            for(String it : ItemData.fullItems())
                assertTrue(it, !ItemData.label(it).equals(it) || it.isEmpty());
            for(int i=1;i<=10;i++) assertFalse(ItemData.component(i).equals(ItemData.COMPONENTS[i]));
            assertEquals("죽음의 검", ItemData.label("Deathblade"));
        } finally { java.util.Locale.setDefault(before); }
    }

    @Test public void itemPropertyTags(){
        assertTrue(ItemData.isAdItem("Infinity Edge"));
        assertTrue(ItemData.isApItem("Rabadon's Deathcap"));
        assertTrue(ItemData.isHealItem("Bloodthirster"));
        // a tank item is none of the damage/heal tags
        assertFalse(ItemData.isAdItem("Bramble Vest"));
        assertFalse(ItemData.isApItem("Bramble Vest"));
        assertFalse(ItemData.isHealItem("Bramble Vest"));
        // junk / null safe
        assertFalse(ItemData.isAdItem("___"));
        assertFalse(ItemData.isApItem(null));
    }
}
