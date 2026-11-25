package com.quitters.location;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.exception.ApiException;
import com.quitters.location.dto.LocationResponse;
import com.quitters.location.dto.LocationUpdateRequest;
import com.quitters.user.UserRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocationService {

    private final UserLocationRepository locations;
    private final UserRepository users;
    private final BioRepository bios;
    private final CityRepository cities;

    public LocationService(UserLocationRepository locations, UserRepository users,
            BioRepository bios, CityRepository cities) {
        this.locations = locations;
        this.users = users;
        this.bios = bios;
        this.cities = cities;
    }

    @Transactional(readOnly = true)
    public LocationResponse getLocation(Long userId) {
        if (!users.existsById(userId)) {
            throw ApiException.notFound();
        }
        return effective(userId, locations.findById(userId)
                .orElseGet(() -> new UserLocationEntity(userId)));
    }

    @Transactional
    public LocationResponse updateLocation(Long userId, LocationUpdateRequest request) {
        users.findByIdForUpdate(userId).orElseThrow(ApiException::notFound);
        UserLocationEntity entity = locations.findById(userId)
                .orElseGet(() -> new UserLocationEntity(userId));
        Point gps = request.latitude() == null ? null
                : new GeometryFactory(new PrecisionModel(), 4326).createPoint(
                        new Coordinate(request.longitude().doubleValue(),
                                request.latitude().doubleValue()));
        entity.setLocation(gps);
        entity.setMaxRadiusKm(request.maxRadiusKm());
        LocationResponse response = effective(userId, entity);
        locations.save(entity);
        return response;
    }

    /** Read editable preferences without turning a derived city centre into saved GPS. */
    @Transactional(readOnly = true)
    public LocationResponse getGpsPreferences(Long userId) {
        if (!users.existsById(userId)) {
            throw ApiException.notFound();
        }
        UserLocationEntity entity = locations.findById(userId)
                .orElseGet(() -> new UserLocationEntity(userId));
        Point gps = entity.getLocation();
        return new LocationResponse(gps == null ? null : gps.getY(),
                gps == null ? null : gps.getX(), entity.getMaxRadiusKm());
    }

    private LocationResponse effective(Long userId, UserLocationEntity entity) {
        Point point = entity.getLocation();
        if (point == null) {
            Long cityId = bios.findById(userId).map(BioEntity::getCityId)
                    .orElseThrow(() -> ApiException.badRequest(
                            "CITY_REQUIRED", "Select a city before using location"));
            point = cities.findById(cityId).map(CityEntity::getLocation)
                    .orElseThrow(ApiException::notFound);
        }
        return new LocationResponse(point.getY(), point.getX(), entity.getMaxRadiusKm());
    }
}
