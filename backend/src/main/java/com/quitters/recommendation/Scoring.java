package com.quitters.recommendation;

import com.quitters.bio.BioEntity;
import java.util.HashSet;
import java.util.Set;

/**
 * The match score from docs/decisions.md section 5.2, from 0 to 100.
 * Pure functions with no database, so the worked examples in section 5.5 are plain unit tests.
 * Every part is symmetric: score(a, b) == score(b, a).
 */
public final class Scoring {

    /** Weaker matches are dropped (section 5.3). One place to tune it after seeding. */
    public static final double MIN_SCORE = 40;

    static final double MENTOR = 35;
    static final double SHARED_STRUGGLE = 25;
    static final double SHARED_INSTEAD = 25;
    static final double CHRONOTYPE = 6;
    static final double CHECK_IN = 5;
    static final double TONE = 4;

    private Scoring() {
    }

    /** The bio fields the score uses, as sets. */
    public record Bio(Set<String> struggles, Set<String> beaten, Set<String> instead,
                      String chronotype, Set<String> checkInStyles, String tone) {

        public static Bio of(BioEntity bio) {
            return new Bio(Set.of(bio.getStruggles()), Set.of(bio.getBeaten()),
                    Set.of(bio.getInstead()), bio.getChronotype(),
                    Set.of(bio.getCheckInStyles()), bio.getTone());
        }
    }

    /**
     * Hard filter 4 (section 3): a mentor link (one of us beat what the other struggles
     * with) or a peer link (we share a struggle). Without one there is nothing to help with.
     */
    public static boolean linked(Bio a, Bio b) {
        return overlaps(a.struggles(), b.beaten())
                || overlaps(b.struggles(), a.beaten())
                || overlaps(a.struggles(), b.struggles());
    }

    /** Linked and strong enough: what the engine and RecommendationCheck both require. */
    public static boolean matches(Bio a, Bio b) {
        return linked(a, b) && score(a, b) >= MIN_SCORE;
    }

    /** Weighted sum of the six parts, rounded to one decimal. */
    public static double score(Bio a, Bio b) {
        double mentor = Math.max(fractionOf(a.struggles(), b.beaten()),
                fractionOf(b.struggles(), a.beaten()));
        double sum = MENTOR * mentor
                + SHARED_STRUGGLE * sharedPart(a.struggles(), b.struggles())
                + SHARED_INSTEAD * sharedPart(a.instead(), b.instead())
                + CHRONOTYPE * sameOrEither(a.chronotype(), b.chronotype(), "FLEXIBLE")
                + CHECK_IN * sharedPart(a.checkInStyles(), b.checkInStyles())
                + TONE * sameOrEither(a.tone(), b.tone(), "EITHER_WORKS");
        return Math.round(sum * 10) / 10.0;
    }

    // share of my struggles that you already beat: |mine ∩ yours| / |mine|
    private static double fractionOf(Set<String> mine, Set<String> yours) {
        return mine.isEmpty() ? 0 : (double) common(mine, yours) / mine.size();
    }

    // shared / min size: all my items inside your longer list is a full match for me
    private static double sharedPart(Set<String> a, Set<String> b) {
        int smaller = Math.min(a.size(), b.size());
        return smaller == 0 ? 0 : (double) common(a, b) / smaller;
    }

    // 1 if equal, or if either side is the "anything works" value
    private static double sameOrEither(String a, String b, String either) {
        return a != null && (a.equals(b) || a.equals(either) || either.equals(b)) ? 1 : 0;
    }

    private static boolean overlaps(Set<String> a, Set<String> b) {
        return common(a, b) > 0;
    }

    private static int common(Set<String> a, Set<String> b) {
        Set<String> both = new HashSet<>(a);
        both.retainAll(b);
        return both.size();
    }
}
