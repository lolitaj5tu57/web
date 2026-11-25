package com.quitters.location.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Null coordinates clear GPS and use the selected city's centre. */
public record LocationUpdateRequest(
        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @NotNull @Min(5) @Max(200) Integer maxRadiusKm) {

    @JsonIgnore
    @AssertTrue(message = "latitude and longitude must both be provided or both omitted")
    public boolean isCoordinatePairValid() {
        return (latitude == null) == (longitude == null);
    }
}
