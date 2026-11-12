package com.quitters.bio;

import com.quitters.bio.dto.BioUpdateRequest;
import com.quitters.exception.ApiException;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import jakarta.validation.Validator;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Computes completeness from current data, including all bio constraints and the name. */
@Service
public class ProfileCompleteness {

    private final UserRepository users;
    private final BioRepository bios;
    private final Validator validator;

    public ProfileCompleteness(UserRepository users, BioRepository bios, Validator validator) {
        this.users = users;
        this.bios = bios;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public boolean isComplete(Long userId) {
        return isComplete(users.findById(userId).orElse(null), bios.findById(userId).orElse(null));
    }

    public boolean isComplete(UserEntity user, BioEntity bio) {
        if (user == null || bio == null || bio.getCityId() == null || user.getName() == null
                || user.getName().strip().length() < 2 || user.getName().strip().length() > 30) {
            return false;
        }
        BioUpdateRequest request = new BioUpdateRequest("selected", list(bio.getStruggles()),
                list(bio.getBeaten()), list(bio.getInstead()), bio.getChronotype(),
                list(bio.getCheckInStyles()), bio.getTone());
        if (!validator.validate(request).isEmpty()) {
            return false;
        }
        try {
            BioService.validateOptions(request);
            return true;
        } catch (ApiException e) {
            return false;
        }
    }

    @Transactional(readOnly = true)
    public void requireComplete(Long userId) {
        if (!isComplete(userId)) {
            throw ApiException.forbidden("PROFILE_INCOMPLETE", "Complete your profile first");
        }
    }

    private static List<String> list(String[] values) {
        return values == null ? null : Arrays.asList(values);
    }
}
