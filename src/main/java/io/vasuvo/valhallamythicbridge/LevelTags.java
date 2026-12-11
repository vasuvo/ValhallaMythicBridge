package io.vasuvo.valhallamythicbridge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Turns a mob level into the text LevelledMobs shows in its nametags. Plain Java, so it is unit tested
 * without a server.
 *
 * @param format the tag text; {@code {level}} and {@code {color}} are replaced
 * @param tiers colour per level range, checked in order; the first match wins
 * @param defaultColor colour for a level no tier covers
 */
public record LevelTags(String format, List<Tier> tiers, String defaultColor) {

    /** Levels {@code min}..{@code max}, both included, get {@code color}. */
    public record Tier(int min, int max, String color) {
        public boolean contains(int level) {
            return level >= min && level <= max;
        }
    }

    public LevelTags {
        tiers = List.copyOf(tiers);
    }

    /**
     * Reads tiers from config keys such as {@code "10-19"}, {@code "100+"} or {@code "7"}, plus an
     * optional {@code "default"}. Order is kept, so the first matching range wins.
     *
     * @throws IllegalArgumentException for a key that isn't a level, a range or "default"
     */
    public static LevelTags parse(String format, Map<String, String> colors) {
        List<Tier> tiers = new ArrayList<>();
        String defaultColor = "";
        for (Map.Entry<String, String> entry : colors.entrySet()) {
            String key = entry.getKey().trim();
            String color = entry.getValue() == null ? "" : entry.getValue();
            if (key.equalsIgnoreCase("default")) {
                defaultColor = color;
            } else {
                tiers.add(parseTier(key, color));
            }
        }
        return new LevelTags(format, tiers, defaultColor);
    }

    private static Tier parseTier(String key, String color) {
        try {
            if (key.endsWith("+")) {
                return new Tier(Integer.parseInt(key.substring(0, key.length() - 1).trim()), Integer.MAX_VALUE, color);
            }
            int dash = key.indexOf('-', 1); // from 1, so a leading minus sign isn't read as the range dash
            if (dash < 0) {
                int level = Integer.parseInt(key);
                return new Tier(level, level, color);
            }
            int min = Integer.parseInt(key.substring(0, dash).trim());
            int max = Integer.parseInt(key.substring(dash + 1).trim());
            if (max < min) throw new IllegalArgumentException("level-tags.colors range '" + key + "' ends before it starts");
            return new Tier(min, max, color);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("level-tags.colors key '" + key
                    + "' must be a level (7), a range (10-19), an open range (100+) or 'default'");
        }
    }

    public String colorFor(int level) {
        for (Tier tier : tiers) {
            if (tier.contains(level)) return tier.color();
        }
        return defaultColor;
    }

    /** The formatted tag, e.g. {@code &#528CFFLv.12}. */
    public String tagFor(int level) {
        return format.replace("{color}", colorFor(level)).replace("{level}", Integer.toString(level));
    }
}
