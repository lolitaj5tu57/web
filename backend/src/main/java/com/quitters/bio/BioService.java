package com.quitters.bio;

import com.quitters.bio.dto.BioResponse;
import com.quitters.bio.dto.BioUpdateRequest;
import com.quitters.exception.ApiException;
import com.quitters.user.UserRepository;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and updates the authenticated user's bio. */
@Service
public class BioService {

    private static final Set<String> HABITS = Set.of(
            "DOOMSCROLLING", "PROCRASTINATION", "REVENGE_BEDTIME", "BINGE_WATCHING",
            "GAMING_MARATHONS", "PHONE_CHECKING", "IMPULSE_SHOPPING", "SNOOZE_BUTTON",
            "SUGAR_SNACKING", "OVERTHINKING", "UNFINISHED_PROJECTS", "TAKEOUT_EVERY_NIGHT");
    private static final Set<String> ACTIVITIES = Set.of(
            "READING", "RUNNING", "GYM", "COOKING", "LEARNING_A_LANGUAGE", "DRAWING",
            "MUSIC", "BOARD_GAMES", "HIKING", "JOURNALING", "SIDE_PROJECT",
            "EARLY_MORNINGS", "MEDITATION", "CO_WORKING");
    private static final Set<String> CHRONOTYPES = Set.of("EARLY_BIRD", "NIGHT_OWL", "FLEXIBLE");
    private static final Set<String> CHECK_IN_STYLES = Set.of(
            "DAILY_TEXTS", "WEEKLY_CALL", "CO_WORKING_SESSIONS");
    private static final Set<String> TONES = Set.of(
            "GENTLE_CHEERLEADER", "STRICT_DRILL_SERGEANT", "EITHER_WORKS");

    private final BioRepository bios;
    private final BioMapper bioMapper;
    private final UserRepository users;

    public BioService(BioRepository bios, BioMapper bioMapper, UserRepository users) {
        this.bios = bios;
        this.bioMapper = bioMapper;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public BioResponse getBio(Long userId) {
        return bios.findById(userId)
                .map(bioMapper::toResponse)
                .orElseGet(() -> bioMapper.emptyResponse(userId));
    }

    @Transactional(readOnly = true)
    public BioResponse getUserBio(Long userId) {
        if (!users.existsById(userId)) {
            throw ApiException.notFound();
        }
        return getBio(userId);
    }

    @Transactional
    public BioResponse updateBio(Long userId, BioUpdateRequest request) {
        validateOptions(request);
        BioEntity entity = bios.findById(userId).orElseGet(BioEntity::new);
        bioMapper.updateEntity(request, userId, entity);
        return bioMapper.toResponse(bios.save(entity));
    }

    private static void validateOptions(BioUpdateRequest request) {
        validateValues("struggles", request.struggles(), HABITS);
        validateValues("beaten", request.beaten(), HABITS);
        validateValues("instead", request.instead(), ACTIVITIES);
        validateValues("checkInStyles", request.checkInStyles(), CHECK_IN_STYLES);
        validateValue("chronotype", request.chronotype(), CHRONOTYPES);
        validateValue("tone", request.tone(), TONES);

        Set<String> overlap = new HashSet<>(request.struggles());
        overlap.retainAll(request.beaten());
        if (!overlap.isEmpty()) {
            throw ApiException.badRequest(
                    "INVALID_BIO", "A habit cannot be both struggled with and beaten");
        }
    }

    private static void validateValues(String field, Iterable<String> values, Set<String> allowed) {
        Set<String> seen = new HashSet<>();
        for (String value : values) {
            validateValue(field, value, allowed);
            if (!seen.add(value)) {
                throw ApiException.badRequest(
                        "INVALID_BIO", field + " must not contain duplicates");
            }
        }
    }

    private static void validateValue(String field, String value, Set<String> allowed) {
        if (!allowed.contains(value)) {
            throw ApiException.badRequest("INVALID_BIO", "Invalid value for " + field);
        }
    }
}
