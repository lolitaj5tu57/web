package com.quitters.user;

import com.quitters.user.dto.AccountResponse;
import com.quitters.user.dto.NameUpdateRequest;
import com.quitters.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    private final UserService users;

    public MeController(UserService users) {
        this.users = users;
    }

    @GetMapping("/me")
    public UserResponse getMe(@AuthenticationPrincipal Long userId) {
        return users.getUser(userId, userId);
    }

    @GetMapping("/me/account")
    public AccountResponse getAccount(@AuthenticationPrincipal Long userId) {
        return users.getAccount(userId);
    }

    @PutMapping("/me")
    public UserResponse updateName(@AuthenticationPrincipal Long userId,
                                   @Valid @RequestBody NameUpdateRequest request) {
        return users.updateName(userId, request);
    }
}
