package com.quitters.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

// The worked examples from docs/decisions.md section 5.5, number for number.
// Plain unit tests: Scoring needs no Spring and no database.
class ScoringTest {

    static final Scoring.Bio MIA = bio("DOOMSCROLLING,COUCH_POTATOING", "", "JIGSAW_PUZZLES,ICE_SWIMMING",
            "EARLY_BIRD", "DAILY_TEXTS", "GENTLE_CHEERLEADER");
    static final Scoring.Bio JONAS = bio("PROCRASTINATION", "DOOMSCROLLING,COUCH_POTATOING",
            "JIGSAW_PUZZLES,LEGO_BUILDING", "EARLY_BIRD", "DAILY_TEXTS,WEEKLY_CALL",
            "STRICT_DRILL_SERGEANT");
    static final Scoring.Bio SARA = bio("DOOMSCROLLING,SUGAR_SNACKING", "",
            "JIGSAW_PUZZLES,ICE_SWIMMING,KNITTING", "FLEXIBLE", "DAILY_TEXTS", "GENTLE_CHEERLEADER");
    static final Scoring.Bio LENA = bio("COUCH_POTATOING,PROCRASTINATION,COFFEE_OVERLOAD", "", "GYM",
            "NIGHT_OWL", "WEEKLY_CALL", "STRICT_DRILL_SERGEANT");
    static final Scoring.Bio TOM = bio("GAMING_MARATHONS", "FRIDGE_STARING", "GYM",
            "NIGHT_OWL", "WEEKLY_CALL", "STRICT_DRILL_SERGEANT");

    @Test
    void mentorMatchMiaAndJonasIs58point5() {
        // mentor 35 + instead 12.5 + chronotype 6 + check-in 5 + tone 0
        assertThat(Scoring.linked(MIA, JONAS)).isTrue();
        assertThat(Scoring.score(MIA, JONAS)).isEqualTo(58.5);
    }

    @Test
    void peerMatchMiaAndSaraIs52point5() {
        // shared struggle 12.5 + instead 25 + chronotype 6 + check-in 5 + tone 4
        assertThat(Scoring.linked(MIA, SARA)).isTrue();
        assertThat(Scoring.score(MIA, SARA)).isEqualTo(52.5);
    }

    @Test
    void weakMatchMiaAndLenaIs12point5AndBelowTheMinimum() {
        // linked (both fight couch potatoing), but nothing else in common
        assertThat(Scoring.linked(MIA, LENA)).isTrue();
        assertThat(Scoring.score(MIA, LENA)).isEqualTo(12.5).isLessThan(Scoring.MIN_SCORE);
    }

    @Test
    void miaAndTomHaveNoLink() {
        assertThat(Scoring.linked(MIA, TOM)).isFalse();
        assertThat(Scoring.linked(TOM, MIA)).isFalse();
    }

    @Test
    void everyPairScoresTheSameBothWays() {
        List<Scoring.Bio> all = List.of(MIA, JONAS, SARA, LENA, TOM);
        for (Scoring.Bio a : all) {
            for (Scoring.Bio b : all) {
                assertThat(Scoring.score(a, b)).isEqualTo(Scoring.score(b, a));
                assertThat(Scoring.linked(a, b)).isEqualTo(Scoring.linked(b, a));
            }
        }
    }

    @Test
    void flexibleAndEitherWorksMatchAnything() {
        Scoring.Bio owl = bio("DOOMSCROLLING", "", "JIGSAW_PUZZLES", "NIGHT_OWL", "DAILY_TEXTS",
                "STRICT_DRILL_SERGEANT");
        Scoring.Bio easy = bio("DOOMSCROLLING", "", "JIGSAW_PUZZLES", "FLEXIBLE", "DAILY_TEXTS",
                "EITHER_WORKS");
        Scoring.Bio bird = bio("DOOMSCROLLING", "", "JIGSAW_PUZZLES", "EARLY_BIRD", "DAILY_TEXTS",
                "GENTLE_CHEERLEADER");
        // shared struggle 25 + instead 25 + check-in 5, plus chronotype 6 and tone 4 or not
        assertThat(Scoring.score(owl, easy)).isEqualTo(65);
        assertThat(Scoring.score(owl, bird)).isEqualTo(55);
    }

    static Scoring.Bio bio(String struggles, String beaten, String instead, String chronotype,
                           String checkIns, String tone) {
        return new Scoring.Bio(set(struggles), set(beaten), set(instead), chronotype,
                set(checkIns), tone);
    }

    static Set<String> set(String csv) {
        return csv.isEmpty() ? Set.of() : Set.of(csv.split(","));
    }
}
