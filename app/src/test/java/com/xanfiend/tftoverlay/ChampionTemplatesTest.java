package com.xanfiend.tftoverlay;

import org.junit.Test;
import static org.junit.Assert.*;

/** Template filename keys must resolve known Korean names to the canonical
 *  English champion, and must never collapse Hangul input to "". */
public class ChampionTemplatesTest {

    @Test public void knownKoreanNameResolvesToCanonicalEnglishKey(){
        assertEquals("akali", ChampionTemplates.templateKey("아칼리"));
        assertEquals("akali", ChampionTemplates.templateKey("Akali"));
        assertEquals("reksai", ChampionTemplates.templateKey("렉사이"));
        assertEquals("reksai", ChampionTemplates.templateKey("렉'사이"));
        assertEquals("shen", ChampionTemplates.templateKey("쉔"));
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
