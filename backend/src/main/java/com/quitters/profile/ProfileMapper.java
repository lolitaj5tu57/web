package com.quitters.profile;

import com.quitters.profile.dto.ProfileResponse;
import com.quitters.profile.dto.ProfileUpdateRequest;
import org.springframework.stereotype.Component;

/** Maps profile text without exposing or changing the stored picture filename. */
@Component
public class ProfileMapper {

    public ProfileResponse toResponse(ProfileEntity entity) {
        return new ProfileResponse(entity.getUserId(), entity.getAboutMe(), entity.getMyGoal());
    }

    public void updateEntity(ProfileUpdateRequest request, ProfileEntity entity) {
        entity.setAboutMe(request.aboutMe());
        entity.setMyGoal(request.myGoal());
    }
}
