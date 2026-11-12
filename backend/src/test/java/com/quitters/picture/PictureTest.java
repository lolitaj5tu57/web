package com.quitters.picture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.quitters.access.AccessService;
import com.quitters.connection.ConnectionRepository;
import com.quitters.exception.ApiException;
import com.quitters.profile.ProfileEntity;
import com.quitters.profile.ProfileRepository;
import com.quitters.recommendation.RecommendationRepository;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class PictureTest {

    private final ProfileRepository profiles = mock(ProfileRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final RecommendationRepository recommendations =
            mock(RecommendationRepository.class);
    private final ConnectionRepository connections = mock(ConnectionRepository.class);
    private final PictureStorageService storage = mock(PictureStorageService.class);

    private final AccessService accessService =
            new AccessService(users, recommendations, connections);

    private final PictureService service =
            new PictureService(profiles, users, accessService, storage);

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        when(users.existsById(1L)).thenReturn(true);
        when(users.findByIdForUpdate(1L))
                .thenReturn(Optional.of(mock(UserEntity.class)));
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void ownerCanReadOwnPicture() {
        ProfileEntity profile = existingPicture();
        when(storage.read("old.png")).thenReturn(new byte[]{1});
        assertThat(service.getPicture(1L, 1L))
                .containsExactly((byte) 1);
    }

    @Test
    void invisibleAndNonexistentUsersReturnNotFound() {
        assertThatThrownBy(() -> service.getPicture(2L, 1L))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.getPicture(1L, 3L))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(profiles, storage);
    }

    @Test
    void recommendedUserCanReadPicture() {
        existingPicture();
        when(recommendations
                .existsByIdUserIdAndIdRecommendedUserId(2L, 1L))
                .thenReturn(true);
        when(storage.read("old.png")).thenReturn(new byte[]{1});
        assertThat(service.getPicture(2L, 1L))
                .containsExactly((byte) 1);
    }

    @Test
    void connectedUserCanReadPicture() {
        existingPicture();
        when(connections
                .existsVisibleConnectionBetweenUsers(2L, 1L))
                .thenReturn(true);
        when(storage.read("old.png")).thenReturn(new byte[]{1});
        assertThat(service.getPicture(2L, 1L))
                .containsExactly((byte) 1);
    }

    @Test
    void replacementDeletesOldFileOnlyAfterCommit() {
        ProfileEntity profile = existingPicture();
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1});
        when(storage.store(file)).thenReturn("new.png");
        service.uploadPicture(1L, file);
        assertThat(profile.getPictureFile()).isEqualTo("new.png");
        verify(storage, never()).delete(any());
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage).delete("old.png");
        verify(storage, never()).delete("new.png");
    }

    @Test
    void rollbackDeletesNewFileAndKeepsOldFile() {
        existingPicture();
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1});
        when(storage.store(file)).thenReturn("new.png");
        service.uploadPicture(1L, file);
        complete(TransactionSynchronization.STATUS_ROLLED_BACK);
        verify(storage).delete("new.png");
        verify(storage, never()).delete("old.png");
    }

    @Test
    void deletionClearsPictureAndDeletesFileAfterCommit() {
        ProfileEntity profile = existingPicture();
        service.deletePicture(1L);
        assertThat(profile.getPictureFile()).isNull();
        verify(storage, never()).delete(any());
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage).delete("old.png");
    }

    @Test
    void uploadCreatesProfileWhenMissing() {
        when(profiles.findById(1L)).thenReturn(Optional.empty());
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1});
        when(storage.store(file)).thenReturn("new.png");
        service.uploadPicture(1L, file);
        verify(profiles).save(argThat(profile ->
                profile.getUserId().equals(1L)
                        && profile.getPictureFile().equals("new.png")));
        complete(TransactionSynchronization.STATUS_COMMITTED);
    }

    private ProfileEntity existingPicture() {
        ProfileEntity profile = new ProfileEntity(1L);
        profile.setPictureFile("old.png");
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        return profile;
    }

    private void complete(int status) {
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(callback -> callback.afterCompletion(status));
    }
}
