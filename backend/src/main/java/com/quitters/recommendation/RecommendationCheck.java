package com.quitters.recommendation;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.bio.ProfileCompleteness;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Is a stored recommendation still true right now? My stored list is only replaced when I
 * open Discover, so in between the other user may have moved, changed their bio or
 * left their profile incomplete. AccessService and connection requests ask this instead of
 * trusting the stored row alone, so access ends the moment the match does.
 * Only the top 10 cut is not checked again: that one changes when I refresh.
 */
@Component
public class RecommendationCheck {

    private final RecommendationRepository recommendations;
    private final BioRepository bios;
    private final ProfileCompleteness completeness;

    public RecommendationCheck(RecommendationRepository recommendations, BioRepository bios,
                               ProfileCompleteness completeness) {
        this.recommendations = recommendations;
        this.bios = bios;
        this.completeness = completeness;
    }

    /** They are in my stored list and the same filters as the engine still let them through. */
    @Transactional(readOnly = true)
    public boolean stillRecommended(long me, long them) {
        if (!recommendations.existsByIdUserIdAndIdRecommendedUserId(me, them)) {
            return false;
        }
        Optional<BioEntity> mine = bios.findById(me);
        Optional<BioEntity> theirs = bios.findById(them);
        return mine.isPresent() && theirs.isPresent()
                && bios.findWithinMutualRadius(me).stream()
                        .anyMatch(bio -> bio.getUserId() == them)
                && completeness.isComplete(me)
                && completeness.isComplete(them)
                && Scoring.matches(Scoring.Bio.of(mine.get()), Scoring.Bio.of(theirs.get()));
    }
}
