package com.quitters.picture;

import com.quitters.access.AccessService;
import com.quitters.exception.ApiException;
import com.quitters.picture.dto.PictureResponse;
import com.quitters.profile.ProfileEntity;
import com.quitters.profile.ProfileRepository;
import com.quitters.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/** Applies picture visibility and keeps stored files in sync with profile transactions. */
@Service
public class PictureService {

    private static final Logger log = LoggerFactory.getLogger(PictureService.class);
    private final ProfileRepository profiles;
    private final UserRepository users;
    private final AccessService accessService;
    private final PictureStorageService storage;

    public PictureService(ProfileRepository profiles, UserRepository users,
            AccessService accessService,
            PictureStorageService storage) {
        this.profiles = profiles;
        this.users = users;
        this.accessService = accessService;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public byte[] getPicture(Long viewerId, Long targetId) {
        if (viewerId == null || targetId == null || !accessService.canView(viewerId, targetId)) {
            throw ApiException.notFound();
        }
        return profiles.findById(targetId).map(ProfileEntity::getPictureFile)
                .map(storage::read).orElse(null);
    }

    @Transactional
    public PictureResponse uploadPicture(Long userId, MultipartFile file) {
        // Lock the user even when no profile exists, so concurrent replacements are serialized.
        users.findByIdForUpdate(userId).orElseThrow(ApiException::notFound);
        ProfileEntity profile = profiles.findById(userId)
                .orElseGet(() -> new ProfileEntity(userId));
        String oldFile = profile.getPictureFile();
        String newFile = storage.store(file);
        scheduleCleanup(oldFile, newFile);
        profile.setPictureFile(newFile);
        profiles.save(profile);
        return new PictureResponse("/users/" + userId + "/picture");
    }

    @Transactional
    public void deletePicture(Long userId) {
        users.findByIdForUpdate(userId).orElseThrow(ApiException::notFound);
        profiles.findById(userId).ifPresent(profile -> {
            String oldFile = profile.getPictureFile();
            scheduleCleanup(oldFile, null);
            profile.setPictureFile(null);
            profiles.save(profile);
        });
    }

    private void scheduleCleanup(String oldFile, String newFile) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                String obsolete = status == STATUS_COMMITTED ? oldFile : newFile;
                if (obsolete != null) {
                    try {
                        storage.delete(obsolete);
                    } catch (RuntimeException e) {
                        log.error("Could not clean up picture {}", obsolete, e);
                    }
                }
            }
        });
    }
}
