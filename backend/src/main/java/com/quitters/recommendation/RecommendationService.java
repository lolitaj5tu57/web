package com.quitters.recommendation;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.bio.ProfileCompleteness;
import com.quitters.connection.ConnectionEntity;
import com.quitters.connection.ConnectionRepository;
import com.quitters.exception.ApiException;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The recommendation engine (docs/decisions.md section 5).
 * Computed live on every request; the result replaces my rows in the recommendations
 * table, so the table always holds "my current top 10". AccessService and connection
 * requests read that table.
 */
@Service
public class RecommendationService {

    static final int MAX_RESULTS = 10;

    private final BioRepository bios;
    private final UserRepository users;
    private final ProfileCompleteness completeness;
    private final ConnectionRepository connections;
    private final DismissalRepository dismissalRows;
    private final RecommendationRepository recommendations;
    private final Dismissals dismissals;

    public RecommendationService(BioRepository bios, UserRepository users,
                                 ProfileCompleteness completeness,
                                 ConnectionRepository connections,
                                 DismissalRepository dismissalRows,
                                 RecommendationRepository recommendations,
                                 Dismissals dismissals) {
        this.bios = bios;
        this.users = users;
        this.completeness = completeness;
        this.connections = connections;
        this.dismissalRows = dismissalRows;
        this.recommendations = recommendations;
        this.dismissals = dismissals;
    }

    /** One scored candidate. */
    record Match(long userId, double score) {
    }

    /** My current top 10, best first. Also stored, replacing my previous list. */
    @Transactional
    public List<Long> recommend(long me) {
        // lock my user row: two tabs refreshing at once would both replace my rows
        users.findByIdForUpdate(me).orElseThrow(ApiException::notFound);
        completeness.requireComplete(me); // 403 PROFILE_INCOMPLETE (section 2.4)
        List<Match> top = topMatches(me);
        recommendations.deleteAllForUser(me);
        recommendations.saveAll(top.stream().map(match -> row(me, match)).toList());
        return top.stream().map(Match::userId).toList();
    }

    /** Never recommend them to me again (and me to them). Only someone in my list. */
    @Transactional
    public void dismiss(long me, long them) {
        if (!recommendations.existsByIdUserIdAndIdRecommendedUserId(me, them)) {
            throw ApiException.notFound();
        }
        dismissals.record(me, them);
    }

    private List<Match> topMatches(long me) {
        BioEntity mine = bios.findById(me).orElseThrow(ApiException::notFound);
        Scoring.Bio myBio = Scoring.Bio.of(mine);
        Set<Long> excluded = excludedUsers(me);
        // filter 3: same city (section 4.1)
        List<BioEntity> sameCity = bios.findAllByCityId(mine.getCityId()).stream()
                .filter(bio -> !excluded.contains(bio.getUserId())) // filters 1, 5, 6
                .toList();
        Map<Long, UserEntity> usersById = users
                .findAllById(sameCity.stream().map(BioEntity::getUserId).toList()).stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
        return sameCity.stream()
                .filter(bio -> completeness.isComplete(usersById.get(bio.getUserId()), bio)) // 2
                .filter(bio -> Scoring.linked(myBio, Scoring.Bio.of(bio))) // filter 4
                .map(bio -> new Match(bio.getUserId(), Scoring.score(myBio, Scoring.Bio.of(bio))))
                .filter(match -> match.score() >= Scoring.MIN_SCORE) // section 5.3
                .sorted(Comparator.comparingDouble(Match::score).reversed()
                        .thenComparingLong(Match::userId)) // tie: lower id first
                .limit(MAX_RESULTS)
                .toList();
    }

    // me, everyone dismissed in either direction, and anyone with a request or a
    // connection with me in either direction (they are in Requests / Connections already)
    private Set<Long> excludedUsers(long me) {
        Set<Long> excluded = new HashSet<>();
        excluded.add(me);
        for (DismissalEntity dismissal : dismissalRows.findAllInvolving(me)) {
            excluded.add(dismissal.getId().getUserId());
            excluded.add(dismissal.getId().getDismissedUserId());
        }
        for (ConnectionEntity connection : connections.findAllInvolving(me)) {
            excluded.add(connection.getRequesterId());
            excluded.add(connection.getAddresseeId());
        }
        return excluded;
    }

    private static RecommendationEntity row(long me, Match match) {
        RecommendationEntity row = new RecommendationEntity();
        row.setId(new RecommendationId(me, match.userId()));
        row.setScore(match.score());
        return row;
    }
}
