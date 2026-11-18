package com.quitters.user;

import com.quitters.user.dto.UserResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping("/users/{targetId}")
    public UserResponse getUser(@AuthenticationPrincipal Long viewerId,
                                @PathVariable Long targetId) {
        return users.getUser(viewerId, targetId);
    }
}
