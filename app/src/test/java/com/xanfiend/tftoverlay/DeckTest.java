package com.xanfiend.tftoverlay;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

/** The deck picked before the game: saved, ordered, limited, and never lost to bad data. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class DeckTest {
    private final Context c = ApplicationProvider.getApplicationContext();

    @Test public void startsEmpty(){
        Deck d=new Deck(c);
        assertEquals(0, d.size());
        assertEquals("", d.title());
    }

    @Test public void everythingPickedSurvivesARestart(){
        Deck d=new Deck(c);
        assertTrue(d.toggle("KaiSa"));
        Deck.Unit u=d.find("KaiSa");
        u.role=Deck.CARRY; u.stars=3; u.note="뒷줄 왼쪽 \"구석\"";
        assertTrue(d.toggleItem(u, "Infinity Edge"));
        d.save(); d.setTitle("  내 덱 ");

        Deck again=new Deck(c);
        assertEquals("내 덱", again.title());
        Deck.Unit r=again.find("KaiSa");
        assertEquals(Deck.CARRY, r.role);
        assertEquals(3, r.stars);
        assertEquals("뒷줄 왼쪽 \"구석\"", r.note);
        assertEquals("Infinity Edge", r.items.get(0));
    }

    @Test public void carryComesFirstThenTheOtherRolesThenCost(){
        Deck d=new Deck(c);
        for(String n : new String[]{"Gnar","Aurora","Lucian","KaiSa","Braum"}) d.toggle(n);
        d.find("KaiSa").role=Deck.CARRY;
        d.find("Aurora").role=Deck.SECOND;
        d.find("Braum").role=Deck.FRONT;
        List<String> names=new ArrayList<>();
        for(Deck.Unit u : d.list()) names.add(u.name);
        assertEquals(java.util.Arrays.asList("KaiSa","Aurora","Braum","Lucian","Gnar"), names);
    }

    @Test public void tappingAgainTakesAChampionOut(){
        Deck d=new Deck(c);
        d.toggle("KaiSa"); d.toggle("KaiSa");
        assertFalse(d.has("KaiSa"));
    }

    @Test public void aFourthItemIsRefused(){
        Deck d=new Deck(c); d.toggle("KaiSa"); Deck.Unit u=d.find("KaiSa");
        List<String> all=ItemData.fullItems();
        for(int i=0;i<Deck.MAX_ITEMS;i++) assertTrue(d.toggleItem(u, all.get(i)));
        assertFalse(d.toggleItem(u, all.get(3)));
        assertEquals(Deck.MAX_ITEMS, u.items.size());
        assertTrue("an item already there can still be taken out", d.toggleItem(u, all.get(0)));
    }

    @Test public void theDeckStopsAtItsLimit(){
        Deck d=new Deck(c); int added=0;
        for(String n : SetData.CHAMPS[1]) if(d.toggle(n)) added++;
        assertEquals(Math.min(Deck.MAX, SetData.CHAMPS[1].length), added);
        assertEquals(added, d.size());
    }

    @Test public void championsOfAnotherSetAreHiddenButKept(){
        Deck d=new Deck(c); d.toggle("KaiSa"); d.toggle("NotInThisSet");
        assertEquals(1, d.size());
        assertTrue(new Deck(c).has("NotInThisSet"));
    }

    @Test public void brokenDataNeverCrashes(){
        for(String bad : new String[]{null,"","not json","{}","[1,null,{}]","[{\"n\":\"KaiSa\",\"r\":99,\"s\":-4,\"i\":7}]"}){
            List<Deck.Unit> l=new ArrayList<>();
            Deck.read(bad, l);
            for(Deck.Unit u : l){
                assertEquals("KaiSa", u.name);
                assertTrue(u.role>=Deck.NONE && u.role<=Deck.TRAIT);
                assertTrue(u.stars>=1 && u.stars<=3);
            }
        }
    }
}
