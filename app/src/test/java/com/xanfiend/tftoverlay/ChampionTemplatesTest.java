package com.xanfiend.tftoverlay;

import org.junit.Test;
import static org.junit.Assert.*;

/** Template filename keys must resolve known Korean names to the canonical
 *  English champion, keep the two Set 19 Akali variants distinct, and must
 *  never collapse Hangul input to "". */
public class ChampionTemplatesTest {

    @Test public void knownKoreanNameResolvesToCanonicalEnglishKey(){
        assertEquals("ahri", ChampionTemplates.templateKey("아리"));
        assertEquals("elise", ChampionTemplates.templateKey("엘리스"));
        assertEquals("kaisa", ChampionTemplates.templateKey("카이사"));
        assertEquals("ksante", ChampionTemplates.templateKey("크산테"));
        assertEquals("baronnashor", ChampionTemplates.templateKey("내셔남작"));
        assertEquals("elise", ChampionTemplates.templateKey("Elise"));
        // bare 아칼리 is shared by both variants -> first variant (K/DA), matching canonicalChamp
        assertEquals("akalikda", ChampionTemplates.templateKey("아칼리"));
    }

    @Test public void akaliVariantsKeepDistinctTemplateKeys(){
        String kda = ChampionTemplates.templateKey("Akali (K/DA)");
        String td  = ChampionTemplates.templateKey("Akali (True Damage)");
        assertEquals("akalikda", kda);
        assertEquals("akalitruedamage", td);
        assertNotEquals("the two Akali units must not share sprite templates", kda, td);
    }

    @Test public void unknownHangulIsPreservedNotStripped(){
        assertEquals("홍길동", ChampionTemplates.templateKey("홍길동"));
        assertNotEquals(ChampionTemplates.templateKey("홍길동"), ChampionTemplates.templateKey("김철수"));
        assertFalse(ChampionTemplates.templateKey("홍길동").isEmpty());
    }

    @Test public void punctuationOnlyOrNullOrEmptyStillYieldsNonEmptyKey(){
        assertFalse(ChampionTemplates.templateKey("!!!").isEmpty());
        assertFalse(ChampionTemplates.templateKey("").isEmpty());
        assertFalse(ChampionTemplates.templateKey(null).isEmpty());
        assertNotEquals(ChampionTemplates.templateKey("!!!"), ChampionTemplates.templateKey("???"));
    }
}
