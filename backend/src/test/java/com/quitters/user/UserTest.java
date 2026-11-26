package com.quitters.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.quitters.access.AccessService;
import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.bio.ProfileCompleteness;
import com.quitters.exception.ErrorHandler;
import com.quitters.profile.ProfileEntity;
import com.quitters.profile.ProfileRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class UserTest {

    private final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private final UserRepository users = mock(UserRepository.class);
    private final BioRepository bios = mock(BioRepository.class);
    private final ProfileRepository profiles = mock(ProfileRepository.class);
    private final AccessService access = mock(AccessService.class);
    private final ProfileCompleteness completeness =
            new ProfileCompleteness(users, bios, factory.getValidator());
    private final UserService service = new UserService(users, profiles, access, completeness);
    private final UserEntity user = mock(UserEntity.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(user.getId()).thenReturn(1L);
        when(user.getName()).thenReturn("Alex");
        when(user.getEmail()).thenReturn("private@example.com");
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(users.save(any())).thenReturn(user);
        when(access.canView(1L, 1L)).thenReturn(true);
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(1L, ""));
        mvc = MockMvcBuilders.standaloneSetup(new MeController(service), new UserController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new ErrorHandler()).build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        factory.close();
    }

    @Test
    void summaryDoesNotLeakAccountDataAndNullPictureMeansPlaceholder() throws Exception {
        mvc.perform(get("/users/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1)).andExpect(jsonPath("$.name").value("Alex"))
                .andExpect(jsonPath("$.pictureUrl").isEmpty())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.token").doesNotExist());
        verify(access).canView(1L, 1L);
        ProfileEntity profile = new ProfileEntity(1L);
        profile.setPictureFile("internal.png");
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        mvc.perform(get("/me")).andExpect(jsonPath("$.pictureUrl").value("/users/1/picture"));
    }

    @Test
    void accountReturnsEmailAndComputesCompletenessFromCurrentData() throws Exception {
        mvc.perform(get("/me/account")).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("private@example.com"))
                .andExpect(jsonPath("$.profileComplete").value(false));
        BioEntity bio = new BioEntity(1L);
        bio.setCityId(1L);
        bio.setStruggles(new String[]{"DOOMSCROLLING"});
        bio.setInstead(new String[]{"JIGSAW_PUZZLES"});
        bio.setChronotype("EARLY_BIRD");
        bio.setCheckInStyles(new String[]{"DAILY_TEXTS"});
        bio.setTone("EITHER_WORKS");
        when(bios.findById(1L)).thenReturn(Optional.of(bio));
        assertThat(completeness.isComplete(1L)).isTrue();
        mvc.perform(get("/me/account")).andExpect(jsonPath("$.profileComplete").value(true));
        when(user.getName()).thenReturn(null);
        assertThat(completeness.isComplete(1L)).isFalse();
        when(user.getName()).thenReturn("Alex");
        bio.setBeaten(new String[]{"DOOMSCROLLING"});
        assertThat(completeness.isComplete(1L)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 31})
    void invalidNameLengthsReturn400(int length) throws Exception {
        mvc.perform(put("/me").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "a".repeat(length) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nameCanBeEditedAndIsTrimmed() throws Exception {
        mvc.perform(put("/me").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  New name  \"}"))
                .andExpect(status().isOk());
        verify(user).setName("New name");
        verify(users).save(user);
    }

    @Test
    void invisibleSummaryReturns404() throws Exception {
        when(users.findById(2L)).thenReturn(Optional.of(user));
        when(access.canView(1L, 2L)).thenReturn(false);
        mvc.perform(get("/users/2")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        verify(users, never()).findById(2L);
        verifyNoInteractions(profiles);
    }

    @Test
    void visibleSummaryReturnsUser() throws Exception {
        when(access.canView(1L, 2L)).thenReturn(true);
        when(user.getId()).thenReturn(2L);
        when(users.findById(2L)).thenReturn(Optional.of(user));
        mvc.perform(get("/users/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.name").value("Alex"));
    }

    @Test
    void missingSummaryReturns404() throws Exception {
        when(access.canView(1L, 2L)).thenReturn(true);
        when(users.findById(2L)).thenReturn(Optional.empty());
        mvc.perform(get("/users/2")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        verifyNoInteractions(profiles);
    }
}
