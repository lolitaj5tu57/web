package com.quitters.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.quitters.location.LocationService;
import com.quitters.location.dto.LocationUpdateRequest;
import com.quitters.recommendation.RecommendationService;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@Sql(
        statements = "TRUNCATE TABLE users RESTART IDENTITY CASCADE",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD
)
class SeedRecommendationIntegrationTest {

    @Autowired
    private SeedRunner runner;

    @Autowired
    private UserRepository users;

    @Autowired
    private RecommendationService recommendations;

    @Autowired
    private LocationService locations;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void seededDistancesDemonstrateProximityAndMutualRadius() {
        runner.run(new DefaultApplicationArguments("--seed=16"));
        List<UserEntity> seeded = users.findAll();
        long mia = findUserId(seeded, "mia@quitters.test");
        long near = findUserId(seeded, "near@quitters.test");
        long mutual = findUserId(seeded, "mutual@quitters.test");
        long far = findUserId(seeded, "far@quitters.test");
        long farbuddy = findUserId(seeded, "farbuddy@quitters.test");

        assertThat(distanceFromTallinn(near)).isBetween(7.9, 8.2);
        assertThat(distanceFromTallinn(mutual)).isBetween(14.9, 15.2);
        assertThat(distanceFromTallinn(far)).isBetween(39.9, 40.3);
        assertThat(distanceFromTallinn(farbuddy)).isBetween(40.9, 41.3);
        assertThat(locations.getGpsPreferences(mia).latitude()).isNull();
        assertThat(recommendations.recommend(mia)).contains(near)
                .doesNotContain(mutual, far, farbuddy);

        // Raising Mia's radius allows Far, but Mutual's own 10 km still excludes Mia.
        locations.updateLocation(mia, new LocationUpdateRequest(null, null, 50));
        assertThat(recommendations.recommend(mia)).contains(near, far, farbuddy)
                .doesNotContain(mutual);

        // Keep Mutual's seeded GPS; change only the radius through the public service.
        var gps = locations.getGpsPreferences(mutual);
        locations.updateLocation(mutual, new LocationUpdateRequest(
                java.math.BigDecimal.valueOf(gps.latitude()),
                java.math.BigDecimal.valueOf(gps.longitude()), 20));
        assertThat(recommendations.recommend(mia)).contains(mutual);
        assertThat(recommendations.recommend(mutual)).contains(mia);

        locations.updateLocation(mia, new LocationUpdateRequest(null, null, 25));
        assertThat(recommendations.recommend(mia)).doesNotContain(far, farbuddy);
    }

    private double distanceFromTallinn(long userId) {
        entityManager.flush();
        return jdbc.queryForObject("""
                SELECT ST_Distance(gps.location, city.location) / 1000.0
                FROM user_locations gps CROSS JOIN cities city
                WHERE gps.user_id = ? AND city.name = 'Tallinn'
                """, Double.class, userId);
    }

    @Test
    void everySeededUserGetsRecommendationsThroughProductionScoring()
            throws Exception {

        // Arrange: create real users, profiles and bios in PostgreSQL.
        runner.run(new DefaultApplicationArguments("--seed=120"));

        List<UserEntity> seededUsers = users.findAll();

        assertThat(seededUsers).hasSize(120);

        // Act: calculate recommendations using the actual service.
        Map<Long, List<Long>> results = new HashMap<>();

        for (UserEntity user : seededUsers) {
            List<Long> userRecommendations =
                    recommendations.recommend(user.getId());

            results.put(user.getId(), userRecommendations);

            // Every seeded user should have at least one match.
            assertThat(userRecommendations)
                    .as("Recommendations for %s", user.getEmail())
                    .isNotEmpty();

            // Recommendation limit.
            assertThat(userRecommendations).hasSizeLessThanOrEqualTo(10);
        }

        // Assert: showcase matching scenarios use production scoring.
        long miaId = findUserId(seededUsers, "mia@quitters.test");
        long jonasId = findUserId(seededUsers, "jonas@quitters.test");
        long saraId = findUserId(seededUsers, "sara@quitters.test");
        long lenaId = findUserId(seededUsers, "lena@quitters.test");
        long tomId = findUserId(seededUsers, "tom@quitters.test");
        long erikId = findUserId(seededUsers, "erik@quitters.test");

        List<Long> miaRecommendations = results.get(miaId);

        assertThat(miaRecommendations)
                .contains(jonasId, saraId)
                .doesNotContain(lenaId, tomId, erikId);
    }

    private long findUserId(List<UserEntity> users, String email) {
        return users.stream()
                .filter(user -> email.equals(user.getEmail()))
                .map(UserEntity::getId)
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("Seed user not found: " + email));
    }
}
