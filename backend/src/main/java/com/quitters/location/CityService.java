package com.quitters.location;

import com.quitters.exception.ApiException;
import com.quitters.location.dto.CityResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads the supported cities in alphabetical order. */
@Service
public class CityService {

    private final CityRepository cities;

    public CityService(CityRepository cities) {
        this.cities = cities;
    }

    @Transactional(readOnly = true)
    public List<CityResponse> getCities() {
        return cities.findAllByOrderByNameAsc().stream()
                .map(city -> new CityResponse(city.getId(), city.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Long resolveCityId(String name) {
        if (name == null || name.isBlank()) {
            throw ApiException.badRequest("INVALID_CITY", "City is required");
        }
        return cities.findByName(name.trim())
                .map(CityEntity::getId)
                .orElseThrow(() -> ApiException.badRequest("INVALID_CITY", "Unknown city"));
    }

    @Transactional(readOnly = true)
    public String resolveCityName(Long cityId) {
        return cityId == null ? null
                : cities.findById(cityId).map(CityEntity::getName).orElse(null);
    }
}
