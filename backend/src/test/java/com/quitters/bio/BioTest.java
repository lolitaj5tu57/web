package com.quitters.bio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quitters.access.AccessService;
import com.quitters.bio.dto.BioResponse;
import com.quitters.bio.dto.BioUpdateRequest;
import com.quitters.exception.ApiException;
import com.quitters.exception.ErrorHandler;
import com.quitters.location.CityService;
import jakarta.validation.Validation;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class BioTest {

    private final BioRepository bios = mock(BioRepository.class);
    private final CityService cities = mock(CityService.class);
    private final AccessService accessService = mock(AccessService.class);
    private final BioService service = new BioService(
            bios, new BioMapper(), accessService, cities);

    @Test
    void invisibleBioReturns404BeforeReadingData() {
        assertThatThrownBy(() -> service.getUserBio(2L, 1L))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(accessService).canView(2L, 1L);
        verifyNoInteractions(bios, cities);
    }

    @Test
    void visibleBioIsReturnedAfterAccessCheck() {
        when(accessService.canView(2L, 1L)).thenReturn(true);
        BioEntity entity = new BioEntity(1L);
        when(bios.findById(1L)).thenReturn(Optional.of(entity));

        assertThat(service.getUserBio(2L, 1L).id()).isEqualTo(1L);
        verify(accessService).canView(2L, 1L);
        verify(bios).findById(1L);
    }

    @Test
    void validUpdatePersistsAllFieldsAndReturnsResolvedCity() {
        BioUpdateRequest request = withList("struggles",
                List.of("DOOMSCROLLING", "COFFEE_OVERLOAD"));
        when(bios.findById(1L)).thenReturn(Optional.empty());
        when(cities.resolveCityId("Tallinn")).thenReturn(10L);
        when(cities.resolveCityName(10L)).thenReturn("Tallinn");
        when(bios.save(any(BioEntity.class))).thenAnswer(call -> call.getArgument(0));

        BioResponse response = service.updateBio(1L, request);

        ArgumentCaptor<BioEntity> saved = ArgumentCaptor.forClass(BioEntity.class);
        verify(bios).save(saved.capture());
        BioEntity entity = saved.getValue();
        assertThat(entity.getUserId()).isEqualTo(1L);
        assertThat(entity.getCityId()).isEqualTo(10L);
        assertThat(entity.getStruggles()).containsExactlyElementsOf(request.struggles());
        assertThat(entity.getBeaten()).containsExactlyElementsOf(request.beaten());
        assertThat(entity.getInstead()).containsExactlyElementsOf(request.instead());
        assertThat(entity.getChronotype()).isEqualTo(request.chronotype());
        assertThat(entity.getCheckInStyles()).containsExactlyElementsOf(request.checkInStyles());
        assertThat(entity.getTone()).isEqualTo(request.tone());
        assertThat(response).isEqualTo(new BioResponse(1L, "Tallinn", request.struggles(),
                request.beaten(), request.instead(), request.chronotype(),
                request.checkInStyles(), request.tone()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"struggles", "beaten", "instead", "chronotype", "checkInStyles", "tone"})
    void unknownChoicesAreRejectedBeforePersistence(String field) {
        BioUpdateRequest valid = withList("struggles", List.of("DOOMSCROLLING"));
        BioUpdateRequest request;
        if (field.equals("chronotype") || field.equals("tone")) {
            request = new BioUpdateRequest(valid.city(), valid.struggles(), valid.beaten(),
                    valid.instead(), field.equals("chronotype") ? "UNKNOWN" : valid.chronotype(),
                    valid.checkInStyles(), field.equals("tone") ? "UNKNOWN" : valid.tone());
        } else {
            request = withList(field, List.of("UNKNOWN"));
        }
        assertInvalidBio(request);
    }

    @Test
    void struggleCannotAlsoBeBeaten() {
        assertInvalidBio(withList("beaten", List.of("DOOMSCROLLING")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"struggles", "beaten", "instead", "checkInStyles"})
    void duplicateSelectionsAreRejected(String field) {
        String value = switch (field) {
            case "struggles" -> "DOOMSCROLLING";
            case "beaten" -> "PROCRASTINATION";
            case "instead" -> "JIGSAW_PUZZLES";
            default -> "DAILY_TEXTS";
        };
        assertInvalidBio(withList(field, List.of(value, value)));
    }

    @Test
    void unknownCityIsRejectedWithoutSaving() {
        BioUpdateRequest valid = withList("struggles", List.of("DOOMSCROLLING"));
        BioUpdateRequest request = new BioUpdateRequest("London", valid.struggles(), valid.beaten(),
                valid.instead(), valid.chronotype(), valid.checkInStyles(), valid.tone());
        when(cities.resolveCityId("London"))
                .thenThrow(ApiException.badRequest("INVALID_CITY", "Unknown city"));

        assertThatThrownBy(() -> service.updateBio(1L, request))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getCode()).isEqualTo("INVALID_CITY");
                });
        verifyNoInteractions(bios);
    }

    private void assertInvalidBio(BioUpdateRequest request) {
        assertThatThrownBy(() -> service.updateBio(1L, request))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getCode()).isEqualTo("INVALID_BIO");
                });
        verifyNoInteractions(bios, cities);
    }

    @Test
    void missingRequiredFieldsAreRejected() {
        BioUpdateRequest request = new BioUpdateRequest(null, null, null, null, null, null, null);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Set<String> fields = factory.getValidator().validate(request).stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(Collectors.toSet());
            assertThat(fields).containsExactlyInAnyOrder(
                    "city", "struggles", "instead", "chronotype", "checkInStyles", "tone");
        }
    }

    @Test
    void blankRequiredStringsAreRejected() {
        BioUpdateRequest request = new BioUpdateRequest(" ", List.of("DOOMSCROLLING"), null,
                List.of("JIGSAW_PUZZLES"), " ", List.of("DAILY_TEXTS"), " ");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactlyInAnyOrder("city", "chronotype", "tone");
        }
    }

    @ParameterizedTest
    @CsvSource({"struggles,0", "struggles,4", "instead,0", "instead,6", "checkInStyles,0"})
    void invalidListSizesAreRejected(String field, int size) {
        BioUpdateRequest request = withList(field, java.util.Collections.nCopies(size, "VALUE"));
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request))
                    .anyMatch(violation -> violation.getPropertyPath().toString().equals(field));
        }
    }


    private static BioUpdateRequest withList(String field, List<String> values) {
        return new BioUpdateRequest("Tallinn",
                field.equals("struggles") ? values : List.of("DOOMSCROLLING"),
                field.equals("beaten") ? values : List.of("PROCRASTINATION"),
                field.equals("instead") ? values : List.of("JIGSAW_PUZZLES"), "EARLY_BIRD",
                field.equals("checkInStyles") ? values : List.of("DAILY_TEXTS"), "EITHER_WORKS");
    }

    @Test
    void nullElementsAreRejectedInEveryList() {
        List<String> nullEntry = Arrays.asList((String) null);
        BioUpdateRequest request = new BioUpdateRequest("Tallinn", nullEntry, nullEntry,
                nullEntry, "EARLY_BIRD", nullEntry, "EITHER_WORKS");

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Set<String> fields = factory.getValidator().validate(request).stream()
                    .map(violation -> violation.getPropertyPath().iterator().next().getName())
                    .collect(Collectors.toSet());
            assertThat(fields).containsExactlyInAnyOrder(
                    "struggles", "beaten", "instead", "checkInStyles");
        }
    }

    @Test
    void omittedBeatenDefaultsToEmptyList() {
        BioUpdateRequest request = new BioUpdateRequest("Tallinn", List.of("DOOMSCROLLING"),
                null, List.of("JIGSAW_PUZZLES"), "EARLY_BIRD", List.of("DAILY_TEXTS"), "EITHER_WORKS");

        assertThat(request.beaten()).isEmpty();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request)).isEmpty();
        }
    }

    @Test
    void missingBioReturnsNotFoundForOwnAndPublicReads() {
        when(bios.findById(1L)).thenReturn(Optional.empty());
        when(accessService.canView(1L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.getBio(1L))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> service.getUserBio(1L, 1L))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void nullListEntryReturnsBadRequestBeforeCallingService() throws Exception {
        BioService service = mock(BioService.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new BioController(service))
                .setControllerAdvice(new ErrorHandler()).build();

        mvc.perform(put("/me/bio").contentType(MediaType.APPLICATION_JSON).content("""
                {
                  "city": "Tallinn",
                  "struggles": [null],
                  "beaten": [],
                  "instead": ["JIGSAW_PUZZLES"],
                  "chronotype": "EARLY_BIRD",
                  "checkInStyles": ["DAILY_TEXTS"],
                  "tone": "EITHER_WORKS"
                }
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
        verifyNoInteractions(service);
    }
}
