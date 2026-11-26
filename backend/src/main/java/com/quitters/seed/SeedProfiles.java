package com.quitters.seed;

import com.quitters.bio.enums.CheckInStyle;
import com.quitters.bio.enums.Chronotype;
import com.quitters.bio.enums.Habit;
import com.quitters.bio.enums.InsteadActivity;
import com.quitters.bio.enums.Tone;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import org.springframework.stereotype.Component;

/** Deterministic demo data, independent of database-generated ids. */
@Component
public class SeedProfiles {

    private static final List<String> CITIES = List.of("Tallinn", "Tartu", "Narva", "Pärnu",
            "Kohtla-Järve", "Jõhvi", "Viljandi", "Rakvere", "Haapsalu", "Kuressaare");
    private static final List<String> NAMES = List.of("Alex", "Robin", "Chris", "Sam", "Taylor",
            "Jamie", "Morgan", "Casey", "Jordan", "Riley", "Avery", "Charlie");
    private static final List<String> PROXIMITY_NAMES =
            List.of("near", "mutual", "far", "farbuddy");
    private static final Map<String, SeedLocation> PROXIMITY_LOCATIONS = Map.of(
            "near@quitters.test", new SeedLocation(59.5090, 24.7536, 25),
            "mutual@quitters.test", new SeedLocation(59.5720, 24.7536, 10),
            "far@quitters.test", new SeedLocation(59.7970, 24.7536, 50),
            "farbuddy@quitters.test", new SeedLocation(59.8060, 24.7536, 50));

    public Optional<SeedLocation> locationFor(String email) {
        return Optional.ofNullable(PROXIMITY_LOCATIONS.get(email));
    }

    public List<SeedProfile> generate(int count) {
        if (count < 6) {
            throw new IllegalArgumentException("Seed count must be at least 6 (the demo accounts)");
        }
        List<SeedProfile> result = new ArrayList<>(showcase());
        Random random = new Random(42);
        while (result.size() < count) {
            int index = result.size();
            if (index >= 12 && index < 16) {
                SeedProfile mentor = result.get(1);
                String name = PROXIMITY_NAMES.get(index - 12);
                result.add(demo(name, index == 12 ? "Tartu" : "Tallinn", mentor.struggles(),
                        mentor.beaten(), mentor.instead(), mentor.chronotype(),
                        mentor.checkInStyles(), mentor.tone()));
                continue;
            }
            SeedProfile template;
            if (index < 12) {
                // Give each showcase user a strong match, including Tom, Lena and Erik.
                template = result.get(index - 6);
            } else if (index % 2 == 1 || index == count - 1) {
                template = result.get(index - 1);
            } else {
                String city = index < count / 2 ? "Tallinn"
                        : CITIES.get(1 + ((index - count / 2) / 2) % (CITIES.size() - 1));
                List<String> struggles = pick(Habit.values(), 1 + random.nextInt(3), random);
                List<String> remaining = new ArrayList<>(Arrays.stream(Habit.values())
                        .map(Enum::name).filter(habit -> !struggles.contains(habit)).toList());
                Collections.shuffle(remaining, random);
                template = new SeedProfile("", "", city, struggles,
                        List.copyOf(remaining.subList(0, random.nextInt(4))),
                        pick(InsteadActivity.values(), 1 + random.nextInt(5), random),
                        Chronotype.values()[random.nextInt(Chronotype.values().length)].name(),
                        pick(CheckInStyle.values(), 1 + random.nextInt(3), random),
                        Tone.values()[random.nextInt(Tone.values().length)].name());
            }
            result.add(new SeedProfile("user" + (index + 1) + "@quitters.test",
                    NAMES.get(random.nextInt(NAMES.size())) + " " + (index + 1), template.city(),
                    template.struggles(), template.beaten(), template.instead(),
                    template.chronotype(), template.checkInStyles(), template.tone()));
        }
        return List.copyOf(result);
    }

    private List<SeedProfile> showcase() {
        return List.of(
                demo("mia", "Tallinn", List.of("DOOMSCROLLING", "COUCH_POTATOING"), List.of(),
                        List.of("JIGSAW_PUZZLES", "ICE_SWIMMING"), "EARLY_BIRD",
                        List.of("DAILY_TEXTS"), "GENTLE_CHEERLEADER"),
                demo("jonas", "Tallinn", List.of("PROCRASTINATION"),
                        List.of("DOOMSCROLLING", "COUCH_POTATOING"),
                        List.of("JIGSAW_PUZZLES", "LEGO_BUILDING"),
                        "EARLY_BIRD", List.of("DAILY_TEXTS", "WEEKLY_CALL"),
                        "STRICT_DRILL_SERGEANT"),
                demo("sara", "Tallinn", List.of("DOOMSCROLLING", "SUGAR_SNACKING"), List.of(),
                        List.of("JIGSAW_PUZZLES", "ICE_SWIMMING", "KNITTING"), "FLEXIBLE",
                        List.of("DAILY_TEXTS"),
                        "GENTLE_CHEERLEADER"),
                demo("lena", "Tallinn",
                        List.of("COUCH_POTATOING", "PROCRASTINATION", "COFFEE_OVERLOAD"),
                        List.of(), List.of("GYM"), "NIGHT_OWL", List.of("WEEKLY_CALL"),
                        "STRICT_DRILL_SERGEANT"),
                demo("tom", "Tallinn", List.of("GAMING_MARATHONS"), List.of("FRIDGE_STARING"),
                        List.of("GYM"), "NIGHT_OWL", List.of("WEEKLY_CALL"),
                        "STRICT_DRILL_SERGEANT"),
                demo("erik", "Tartu", List.of("PROCRASTINATION"),
                        List.of("DOOMSCROLLING", "COUCH_POTATOING"),
                        List.of("JIGSAW_PUZZLES", "LEGO_BUILDING"),
                        "EARLY_BIRD", List.of("DAILY_TEXTS", "WEEKLY_CALL"),
                        "STRICT_DRILL_SERGEANT"));
    }

    private SeedProfile demo(String name, String city, List<String> struggles, List<String> beaten,
            List<String> instead, String chronotype, List<String> styles, String tone) {
        return new SeedProfile(name + "@quitters.test",
                Character.toUpperCase(name.charAt(0)) + name.substring(1), city,
                struggles, beaten, instead, chronotype, styles, tone);
    }

    private <E extends Enum<E>> List<String> pick(E[] values, int count, Random random) {
        List<String> options = new ArrayList<>(Arrays.stream(values).map(Enum::name).toList());
        Collections.shuffle(options, random);
        return List.copyOf(options.subList(0, count));
    }

    public record SeedProfile(String email, String name, String city, List<String> struggles,
                              List<String> beaten, List<String> instead, String chronotype,
                              List<String> checkInStyles, String tone) {
    }

    public record SeedLocation(double latitude, double longitude, int maxRadiusKm) {
    }
}
