package com.quitters.recommendation;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * "We never see each other again" (docs/decisions.md section 7), in one place for every way
 * it happens: dismissing a recommendation, declining a request, and disconnecting.
 */
@Component
public class Dismissals {

    private final DismissalRepository dismissals;
    private final RecommendationRepository recommendations;

    public Dismissals(DismissalRepository dismissals, RecommendationRepository recommendations) {
        this.dismissals = dismissals;
        this.recommendations = recommendations;
    }

    /**
     * Record that I dismissed them, and drop any stored recommendation between us, so
     * profile access (AccessService) ends now, not at the next recommendation refresh.
     */
    @Transactional
    public void record(long me, long them) {
        if (!dismissals.existsByIdUserIdAndIdDismissedUserId(me, them)) {
            dismissals.save(new DismissalEntity(me, them));
        }
        recommendations.deleteByIdUserIdAndIdRecommendedUserId(me, them);
        recommendations.deleteByIdUserIdAndIdRecommendedUserId(them, me);
    }
}
