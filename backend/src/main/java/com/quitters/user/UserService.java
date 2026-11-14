package com.quitters.user;

import com.quitters.access.AccessService;
import com.quitters.bio.ProfileCompleteness;
import com.quitters.exception.ApiException;
import com.quitters.profile.ProfileEntity;
import com.quitters.profile.ProfileRepository;
import com.quitters.user.dto.AccountResponse;
import com.quitters.user.dto.NameUpdateRequest;
import com.quitters.user.dto.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final AccessService access;
    private final ProfileCompleteness completeness;

    public UserService(UserRepository users, ProfileRepository profiles, AccessService access,
                       ProfileCompleteness completeness) {
        this.users = users;
        this.profiles = profiles;
        this.access = access;
        this.completeness = completeness;
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long viewerId, Long targetId) {
        if (!access.canView(viewerId, targetId)) {
            throw ApiException.notFound();
        }
        return summary(users.findById(targetId).orElseThrow(ApiException::notFound));
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long userId) {
        UserEntity user = users.findById(userId).orElseThrow(ApiException::notFound);
        return new AccountResponse(userId, user.getEmail(), completeness.isComplete(userId));
    }

    @Transactional
    public UserResponse updateName(Long userId, NameUpdateRequest request) {
        UserEntity user = users.findByIdForUpdate(userId).orElseThrow(ApiException::notFound);
        user.setName(request.name());
        return summary(users.save(user));
    }

    private UserResponse summary(UserEntity user) {
        String pictureUrl = profiles.findById(user.getId()).map(ProfileEntity::getPictureFile)
                .map(file -> "/users/" + user.getId() + "/picture").orElse(null);
        return new UserResponse(user.getId(), user.getName(), pictureUrl);
    }
}
