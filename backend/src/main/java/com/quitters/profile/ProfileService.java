package com.quitters.profile;

import com.quitters.access.AccessService;
import com.quitters.exception.ApiException;
import com.quitters.profile.dto.ProfileResponse;
import com.quitters.profile.dto.ProfileUpdateRequest;
import com.quitters.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads visible profiles and updates the authenticated user's profile text. */
@Service
public class ProfileService {

    private final ProfileRepository profiles;
    private final ProfileMapper mapper;
    private final UserRepository users;
    private final AccessService accessService;

    public ProfileService(ProfileRepository profiles, ProfileMapper mapper, UserRepository users,
            AccessService accessService) {
        this.profiles = profiles;
        this.mapper = mapper;
        this.users = users;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Long userId) {
        if (!users.existsById(userId)) {
            throw ApiException.notFound();
        }
        return readProfile(userId);
    }

    @Transactional(readOnly = true)
    public ProfileResponse getUserProfile(Long viewerId, Long targetId) {
        if (viewerId == null || targetId == null || !accessService.canView(viewerId, targetId)) {
            throw ApiException.notFound();
        }
        return readProfile(targetId);
    }

    @Transactional
    public ProfileResponse updateProfile(Long userId, ProfileUpdateRequest request) {
        // Share the picture layer's lock to avoid concurrent text/picture updates losing data.
        users.findByIdForUpdate(userId).orElseThrow(ApiException::notFound);
        ProfileEntity entity = profiles.findById(userId).orElseGet(() -> new ProfileEntity(userId));
        mapper.updateEntity(request, entity);
        return mapper.toResponse(profiles.save(entity));
    }

    private ProfileResponse readProfile(Long userId) {
        return profiles.findById(userId).map(mapper::toResponse)
                .orElseGet(() -> new ProfileResponse(userId, null, null));
    }
}
