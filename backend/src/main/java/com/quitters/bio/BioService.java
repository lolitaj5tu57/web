package com.quitters.bio;

import com.quitters.access.AccessService;
import com.quitters.bio.dto.BioResponse;
import com.quitters.bio.dto.BioUpdateRequest;
import com.quitters.bio.enums.CheckInStyle;
import com.quitters.bio.enums.Chronotype;
import com.quitters.bio.enums.Habit;
import com.quitters.bio.enums.InsteadActivity;
import com.quitters.bio.enums.Tone;
import com.quitters.exception.ApiException;
import com.quitters.location.CityService;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and updates the authenticated user's bio. */
@Service
public class BioService {

    private final BioRepository bios;
    private final BioMapper bioMapper;
    private final CityService cityService;
    private final AccessService accessService;

    public BioService(BioRepository bios, BioMapper bioMapper, AccessService accessService,
            CityService cityService) {
        this.bios = bios;
        this.bioMapper = bioMapper;
        this.accessService = accessService;
        this.cityService = cityService;
    }

    @Transactional(readOnly = true)
    public BioResponse getBio(Long userId) {
        return bios.findById(userId)
                .map(this::toResponse)
                .orElseThrow(ApiException::notFound);
    }

    @Transactional(readOnly = true)
    public BioResponse getUserBio(Long viewerId, Long targetId) {
        if (viewerId == null || targetId == null || !accessService.canView(viewerId, targetId)) {
            throw ApiException.notFound();
        }
        return getBio(targetId);
    }

    @Transactional
    public BioResponse updateBio(Long userId, BioUpdateRequest request) {
        validateOptions(request);
        Long cityId = cityService.resolveCityId(request.city());
        BioEntity entity = bios.findById(userId).orElseGet(BioEntity::new);
        bioMapper.updateEntity(request, userId, cityId, entity);
        return toResponse(bios.save(entity));
    }

    private BioResponse toResponse(BioEntity entity) {
        String city = entity.getCityId() == null
                ? null
                : cityService.resolveCityName(entity.getCityId());
        return bioMapper.toResponse(entity, city);
    }

    static void validateOptions(BioUpdateRequest request) {
        validateValues("struggles", request.struggles(), Habit.class);
        validateValues("beaten", request.beaten(), Habit.class);
        validateValues("instead", request.instead(), InsteadActivity.class);
        validateValues("checkInStyles", request.checkInStyles(), CheckInStyle.class);
        validateValue("chronotype", request.chronotype(), Chronotype.class);
        validateValue("tone", request.tone(), Tone.class);

        Set<String> overlap = new HashSet<>(request.struggles());
        overlap.retainAll(request.beaten());
        if (!overlap.isEmpty()) {
            throw ApiException.badRequest(
                    "INVALID_BIO", "A habit cannot be both struggled with and beaten");
        }
    }

    private static <E extends Enum<E>> void validateValues(String field, Iterable<String> values,
            Class<E> allowed) {
        Set<String> seen = new HashSet<>();
        for (String value : values) {
            validateValue(field, value, allowed);
            if (!seen.add(value)) {
                throw ApiException.badRequest(
                        "INVALID_BIO", field + " must not contain duplicates");
            }
        }
    }

    private static <E extends Enum<E>> void validateValue(String field, String value,
            Class<E> allowed) {
        try {
            if (value != null) {
                Enum.valueOf(allowed, value);
                return;
            }
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_BIO", "Invalid value for " + field);
        }
        throw ApiException.badRequest("INVALID_BIO", "Invalid value for " + field);
    }
}
