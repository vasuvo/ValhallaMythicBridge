package io.vasuvo.valhallamythicbridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LevelTagsTest {

    private static LevelTags shipped() {
        Map<String, String> colors = new LinkedHashMap<>();
        colors.put("0-9", "&#22E76B");
        colors.put("10-19", "&#528CFF");
        colors.put("20-34", "&#FFCD56");
        colors.put("35-49", "&#FE803C");
        colors.put("50-74", "&#F2003D");
        colors.put("75+", "&#B447FF");
        colors.put("default", "&f");
        return LevelTags.parse("{color}Lv.{level}", colors);
    }

    @Test
    void tagUsesTheColourOfTheLevelsRange() {
        LevelTags tags = shipped();
        assertEquals("&#22E76BLv.0", tags.tagFor(0));
        assertEquals("&#22E76BLv.9", tags.tagFor(9));
        assertEquals("&#528CFFLv.10", tags.tagFor(10));
        assertEquals("&#FFCD56Lv.23", tags.tagFor(23));
        assertEquals("&#B447FFLv.75", tags.tagFor(75));
        assertEquals("&#B447FFLv.250", tags.tagFor(250));
    }

    @Test
    void uncoveredLevelGetsTheDefaultColour() {
        LevelTags tags = LevelTags.parse("{color}{level}", Map.of("1-5", "&a", "default", "&7"));
        assertEquals("&76", tags.tagFor(6));
        assertEquals("&a3", tags.tagFor(3));
    }

    @Test
    void firstMatchingRangeWins() {
        Map<String, String> colors = new LinkedHashMap<>();
        colors.put("5", "&c");
        colors.put("0-9", "&a");
        LevelTags tags = LevelTags.parse("{color}", colors);
        assertEquals("&c", tags.tagFor(5));
        assertEquals("&a", tags.tagFor(4));
    }

    @Test
    void noDefaultMeansNoColour() {
        assertEquals("Lv.3", LevelTags.parse("{color}Lv.{level}", Map.of()).tagFor(3));
    }

    @Test
    void badKeysAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> LevelTags.parse("{level}", Map.of("ten", "&a")));
        assertThrows(IllegalArgumentException.class, () -> LevelTags.parse("{level}", Map.of("9-1", "&a")));
    }
}
