package com.quitters.bio;

import com.quitters.bio.dto.BioResponse;
import com.quitters.bio.dto.BioUpdateRequest;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;

/** Converts bio entities to and from the public bio API shape. */
@Component
public class BioMapper {

    public BioResponse toResponse(BioEntity entity, String city) {
        return new BioResponse(
                entity.getUserId(),
                city,
                toList(entity.getStruggles()),
                toList(entity.getBeaten()),
                toList(entity.getInstead()),
                entity.getChronotype(),
                toList(entity.getCheckInStyles()),
                entity.getTone());
    }

    public void updateEntity(BioUpdateRequest request, Long userId, Long cityId, BioEntity entity) {
        entity.setUserId(userId);
        entity.setCityId(cityId);
        entity.setStruggles(request.struggles().toArray(String[]::new));
        entity.setBeaten(request.beaten().toArray(String[]::new));
        entity.setInstead(request.instead().toArray(String[]::new));
        entity.setChronotype(request.chronotype());
        entity.setCheckInStyles(request.checkInStyles().toArray(String[]::new));
        entity.setTone(request.tone());
    }

    private static List<String> toList(String[] values) {
        return List.copyOf(Arrays.asList(values));
    }
}
