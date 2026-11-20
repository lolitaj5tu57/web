package com.quitters.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.quitters.recommendation.RecommendationService;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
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
