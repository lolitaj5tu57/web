package com.quitters.bio;

import com.quitters.bio.dto.BioResponse;
import com.quitters.bio.dto.BioUpdateRequest;
import com.quitters.exception.ApiException;
import com.quitters.location.CityEntity;
import com.quitters.location.CityRepository;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;

/** Converts bio entities to and from the public bio API shape. */
@Component
public class BioMapper {

    private final CityRepository cities;

    public BioMapper(CityRepository cities) {
        this.cities = cities;
    }

    public BioResponse toResponse(BioEntity entity) {
        String city = entity.getCityId() == null
                ? null
                : cities.findById(entity.getCityId()).map(CityEntity::getName).orElse(null);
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

    public BioResponse emptyResponse(Long userId) {
        return new BioResponse(
                userId, null, List.of(), List.of(), List.of(), null, List.of(), null);
    }

    public void updateEntity(BioUpdateRequest request, Long userId, BioEntity entity) {
        entity.setUserId(userId);
        entity.setCityId(resolveCityId(request.city()));
        entity.setStruggles(request.struggles().toArray(String[]::new));
        entity.setBeaten(request.beaten().toArray(String[]::new));
        entity.setInstead(request.instead().toArray(String[]::new));
        entity.setChronotype(request.chronotype());
        entity.setCheckInStyles(request.checkInStyles().toArray(String[]::new));
        entity.setTone(request.tone());
    }

    private Long resolveCityId(String cityName) {
        if (cityName == null) {
            return null;
        }
        return cities.findByName(cityName)
                .map(CityEntity::getId)
                .orElseThrow(() -> ApiException.badRequest("INVALID_CITY", "Unknown city"));
    }

    private static List<String> toList(String[] values) {
        return List.copyOf(Arrays.asList(values));
    }
}
