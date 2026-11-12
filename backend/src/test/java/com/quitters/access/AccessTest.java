
package com.quitters.access;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import com.quitters.connection.ConnectionRepository;
import com.quitters.exception.ApiException;
import com.quitters.recommendation.RecommendationRepository;
import com.quitters.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccessServiceTest {

    @Mock
    UserRepository users;

    @Mock
    RecommendationRepository recommendations;

    @Mock
    ConnectionRepository connections;

    AccessService accessService;

    @BeforeEach
    void setUp() {
        accessService = new AccessService(users, recommendations, connections);
    }

    @Test
    void nullViewerIdThrowsNotFound() {
        assertThatThrownBy(() -> accessService.requireVisible(null, 2L))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(users, recommendations, connections);
    }

    @Test
    void nullTargetIdThrowsNotFound() {
        assertThatThrownBy(() -> accessService.requireVisible(1L, null))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(users, recommendations, connections);
    }

    @Test
    void userCanViewOwnProfileWithoutRepositoryChecks() {
        accessService.requireVisible(1L, 1L);
        verifyNoInteractions(users, recommendations, connections);
    }

    @Test
    void recommendedUserIsVisible() {
        when(users.existsById(2L)).thenReturn(true);
        when(recommendations
                .existsByIdUserIdAndIdRecommendedUserId(1L, 2L))
                .thenReturn(true);
        accessService.requireVisible(1L, 2L);
        verify(users).existsById(2L);
        verify(recommendations)
                .existsByIdUserIdAndIdRecommendedUserId(1L, 2L);
        verifyNoInteractions(connections);
    }

    @Test
    void userWithVisibleConnectionIsVisible() {
        when(users.existsById(2L)).thenReturn(true);
        when(recommendations
                .existsByIdUserIdAndIdRecommendedUserId(1L, 2L))
                .thenReturn(false);
        when(connections
                .existsVisibleConnectionBetweenUsers(1L, 2L))
                .thenReturn(true);
        accessService.requireVisible(1L, 2L);
        verify(users).existsById(2L);
        verify(recommendations)
                .existsByIdUserIdAndIdRecommendedUserId(1L, 2L);
        verify(connections)
                .existsVisibleConnectionBetweenUsers(1L, 2L);
    }

    @Test
    void nonexistentUserThrowsNotFound() {
        when(users.existsById(2L)).thenReturn(false);
        assertThatThrownBy(() -> accessService.requireVisible(1L, 2L))
                .isInstanceOf(ApiException.class);
        verify(users).existsById(2L);
        verifyNoInteractions(recommendations, connections);
    }

    @Test
    void userWithoutRecommendationOrConnectionThrowsNotFound() {
        when(users.existsById(2L)).thenReturn(true);
        when(recommendations
                .existsByIdUserIdAndIdRecommendedUserId(1L, 2L))
                .thenReturn(false);
        when(connections
                .existsVisibleConnectionBetweenUsers(1L, 2L))
                .thenReturn(false);
        assertThatThrownBy(() -> accessService.requireVisible(1L, 2L))
                .isInstanceOf(ApiException.class);
    }
}
