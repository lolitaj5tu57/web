package com.quitters.location;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.exception.ApiException;
import com.quitters.location.dto.LocationUpdateRequest;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class LocationTest {

    @Autowired
    private LocationService locations;
    @Autowired
    private UserLocationRepository rows;
    @Autowired
    private UserRepository users;
    @Autowired
    private BioRepository bios;
    @Autowired
    private CityRepository cities;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    private Long userId;

    @BeforeEach
    void createUser() {
        UserEntity user = users.saveAndFlush(new UserEntity(
                UUID.randomUUID() + "@location.test", "test-hash"));
        userId = user.getId();
        BioEntity bio = new BioEntity(userId);
        bio.setCityId(cities.findByName("Tallinn").orElseThrow().getId());
        bios.saveAndFlush(bio);
    }

    @Test
    void noGpsUsesCurrentCityAndDefaultRadiusWithoutPersistingGps() {
        assertThat(locations.getGpsPreferences(userId).latitude()).isNull();
        assertThat(locations.getGpsPreferences(userId).maxRadiusKm()).isEqualTo(25);
        var response = locations.getLocation(userId);
        assertThat(response.latitude()).isCloseTo(59.4370, within(0.000001));
        assertThat(response.longitude()).isCloseTo(24.7536, within(0.000001));
        assertThat(response.maxRadiusKm()).isEqualTo(25);
        assertThat(rows.findById(userId)).isEmpty();
        BioEntity bio = bios.findById(userId).orElseThrow();
        bio.setCityId(cities.findByName("Tartu").orElseThrow().getId());
        bios.saveAndFlush(bio);
        assertThat(locations.getLocation(userId).latitude())
                .isCloseTo(58.3776, within(0.000001));
    }

    @Test
    void gpsRoundTripsThroughPostgisAndCanBeCleared() {
        locations.updateLocation(userId, request("58.5", "25.1", 50));
        entityManager.flush();
        entityManager.clear();
        assertThat(locations.getLocation(userId).latitude()).isEqualTo(58.5);
        assertThat(locations.getLocation(userId).longitude()).isEqualTo(25.1);
        assertThat(locations.getLocation(userId).maxRadiusKm()).isEqualTo(50);
        assertThat(locations.getGpsPreferences(userId).latitude()).isEqualTo(58.5);
        assertThat(jdbc.queryForObject("SELECT ST_SRID(location::geometry)"
                + " FROM user_locations WHERE user_id = ?", Integer.class, userId))
                .isEqualTo(4326);
        locations.updateLocation(userId, request(null, null, 25));
        entityManager.flush();
        entityManager.clear();
        assertThat(rows.findById(userId).orElseThrow().getLocation()).isNull();
        assertThat(locations.getLocation(userId).latitude())
                .isCloseTo(59.4370, within(0.000001));
    }

    @Test
    void cityChangeDoesNotReplaceSharedGps() {
        locations.updateLocation(userId, request("58.5", "25.1", 5));
        bios.findById(userId).orElseThrow().setCityId(
                cities.findByName("Tartu").orElseThrow().getId());
        assertThat(locations.getLocation(userId).latitude()).isEqualTo(58.5);
    }

    @Test
    void missingCityWithoutGpsIsAnExplicitError() {
        bios.findById(userId).orElseThrow().setCityId(null);
        assertThatThrownBy(() -> locations.getLocation(userId))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo("CITY_REQUIRED"));
    }

    @ParameterizedTest
    @CsvSource({"91,25,25", "-91,25,25", "59,181,25", "59,-181,25",
            "59,25,4", "59,25,201", "59,,25", ",25,25", "59,25,"})
    void invalidInputIsRejected(String latitude, String longitude, Integer radius) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request(latitude, longitude, radius)))
                    .isNotEmpty();
        }
    }

    @ParameterizedTest
    @CsvSource({"90,180,5", "-90,-180,200", ",,25"})
    void validBoundariesAndGpsResetAreAccepted(String latitude, String longitude, Integer radius) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request(latitude, longitude, radius)))
                    .isEmpty();
        }
    }

    @ParameterizedTest
    @CsvSource({"4", "201"})
    void databaseRejectsInvalidRadius(int radius) {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO user_locations (user_id, max_radius_km) VALUES (?, ?)", userId, radius))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void migrationCreatesGeographyIndexAndDefaultRadius() {
        jdbc.update("INSERT INTO user_locations (user_id) VALUES (?)", userId);
        assertThat(locations.getLocation(userId).maxRadiusKm()).isEqualTo(25);
        assertThat(jdbc.queryForObject("SELECT indexdef FROM pg_indexes"
                + " WHERE schemaname = current_schema()"
                + " AND indexname = 'user_locations_location_gix'", String.class))
                .contains("USING gist (location)");
    }

    private LocationUpdateRequest request(String latitude, String longitude, Integer radius) {
        return new LocationUpdateRequest(latitude == null ? null : new BigDecimal(latitude),
                longitude == null ? null : new BigDecimal(longitude), radius);
    }
}
