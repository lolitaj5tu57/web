
package com.quitters.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.quitters.access.AccessService;
import com.quitters.connection.ConnectionRepository;
import com.quitters.exception.ApiException;
import com.quitters.exception.ErrorHandler;
import com.quitters.profile.dto.ProfileResponse;
import com.quitters.profile.dto.ProfileUpdateRequest;
import com.quitters.recommendation.RecommendationRepository;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProfileTest {

    private final ProfileRepository profiles = mock(ProfileRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final RecommendationRepository recommendations =
            mock(RecommendationRepository.class);
    private final ConnectionRepository connections = mock(ConnectionRepository.class);

    private final AccessService accessService =
            new AccessService(users, recommendations, connections);

    private final ProfileService service =
            new ProfileService(profiles, new ProfileMapper(), users, accessService);

    @ParameterizedTest
    @CsvSource({
            "500,200,true",
            "501,200,false",
            "500,201,false"
    })

    void validatesTextLengthBoundaries(
            int aboutLength, int goalLength, boolean valid) {
        var request = new ProfileUpdateRequest(
                "a".repeat(aboutLength),
                "g".repeat(goalLength));
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request).isEmpty())
                    .isEqualTo(valid);
        }
    }

    @Test
    void optionalTextIsNormalized() {
        var request = new ProfileUpdateRequest("  Hello  ", "  Goal  ");
        assertThat(request)
                .isEqualTo(new ProfileUpdateRequest("Hello", "Goal"));
        var blank = new ProfileUpdateRequest(" \n ", null);
        assertThat(blank.aboutMe()).isNull();
        assertThat(blank.myGoal()).isNull();
    }

    @Test
    void createsProfileOnFirstUpdate() {
        when(users.findByIdForUpdate(1L))
                .thenReturn(java.util.Optional.of(mock(UserEntity.class)));
        when(profiles.save(any(ProfileEntity.class)))
                .thenAnswer(call -> call.getArgument(0));
        ProfileResponse response = service.updateProfile(
                1L, new ProfileUpdateRequest("Hello", "Goal"));
        assertThat(response)
                .isEqualTo(new ProfileResponse(1L, "Hello", "Goal"));
        verify(profiles).save(any(ProfileEntity.class));
    }

    @Test
    void updatePreservesPictureAndCanClearText() {
        ProfileEntity entity = new ProfileEntity(1L);
        entity.setPictureFile("picture.png");
        entity.setAboutMe("Old text");
        when(users.findByIdForUpdate(1L))
                .thenReturn(java.util.Optional.of(mock(UserEntity.class)));
        when(profiles.findById(1L))
                .thenReturn(java.util.Optional.of(entity));
        when(profiles.save(entity)).thenReturn(entity);
        ProfileResponse response = service.updateProfile(
                1L, new ProfileUpdateRequest(null, "Goal"));
        assertThat(response.aboutMe()).isNull();
        assertThat(response.myGoal()).isEqualTo("Goal");
        assertThat(entity.getPictureFile()).isEqualTo("picture.png");
        verify(profiles).save(entity);
    }

    @Test
    void existingUserWithoutProfileHasEmptyOptionalText() {
        when(users.existsById(1L)).thenReturn(true);
        assertThat(service.getProfile(1L))
                .isEqualTo(new ProfileResponse(1L, null, null));
    }

    @Test
    void recommendedUserCanViewProfile() {
        ProfileEntity entity = new ProfileEntity(1L);
        entity.setAboutMe("Hello");

        when(users.existsById(1L)).thenReturn(true);
        when(recommendations
                .existsByIdUserIdAndIdRecommendedUserId(2L, 1L))
                .thenReturn(true);
        when(profiles.findById(1L))
                .thenReturn(java.util.Optional.of(entity));

        assertThat(service.getUserProfile(2L, 1L).aboutMe())
                .isEqualTo("Hello");
    }

    @Test
    void connectedUserCanViewProfile() {
        ProfileEntity entity = new ProfileEntity(1L);

        when(users.existsById(1L)).thenReturn(true);
        when(recommendations
                .existsByIdUserIdAndIdRecommendedUserId(2L, 1L))
                .thenReturn(false);
        when(connections
                .existsVisibleConnectionBetweenUsers(2L, 1L))
                .thenReturn(true);
        when(profiles.findById(1L))
                .thenReturn(java.util.Optional.of(entity));
        assertThat(service.getUserProfile(2L, 1L).id())
                .isEqualTo(1L);
    }

    @Test
    void invisibleUserCannotViewProfile() {
        when(users.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.getUserProfile(2L, 1L))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(profiles);
    }

    @Test
    void nonexistentUserCannotReadOrUpdateProfile() {
        assertThatThrownBy(() -> service.getProfile(99L))
                .isInstanceOf(ApiException.class);

        assertThatThrownBy(() -> service.updateProfile(
                99L, new ProfileUpdateRequest(null, null)))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(profiles);
    }

    @Test
    void oversizedTextReturnsHttp400BeforeServiceCall() throws Exception {
        ProfileService mockedService = mock(ProfileService.class);

        var mvc = MockMvcBuilders
                .standaloneSetup(new ProfileController(mockedService))
                .setControllerAdvice(new ErrorHandler())
                .build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aboutMe\":\"" + "a".repeat(501)
                                + "\",\"myGoal\":null}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.error").value("VALIDATION_FAILED"));

        verifyNoInteractions(mockedService);
    }
}
