package com.quitters.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.bio.ProfileCompleteness;
import com.quitters.location.CityService;
import com.quitters.location.UserLocationRepository;
import com.quitters.profile.ProfileRepository;
import com.quitters.seed.SeedProfiles.SeedProfile;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import jakarta.validation.Validation;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class SeedTest {

    private final UserRepository users = mock(UserRepository.class);
    private final ProfileRepository profiles = mock(ProfileRepository.class);
    private final BioRepository bios = mock(BioRepository.class);
    private final CityService cities = mock(CityService.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final SeedProfiles data = new SeedProfiles();
    private final UserLocationRepository locations = mock(UserLocationRepository.class);
    private final SeedRunner runner = new SeedRunner(
            users, profiles, bios, cities, passwords, data, locations);

    @Test
    void seedIsOptInAndSkipsExistingUsers() {
        runner.run(new DefaultApplicationArguments());
        verifyNoInteractions(users, profiles, bios, cities, passwords);
        when(users.count()).thenReturn(1L);
        runner.run(new DefaultApplicationArguments("--seed"));
        verify(users, never()).saveAndFlush(any());
        verifyNoInteractions(profiles, bios, cities, passwords);
    }

    @ParameterizedTest
    @ValueSource(strings = {"--seed=abc", "--seed=", "--seed=0", "--seed=-1", "--seed=5"})
    void invalidCountDoesNotWriteAnything(String option) {
        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(option)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(users, profiles, bios, cities, passwords);
    }

    @ParameterizedTest
    @ValueSource(strings = {"--seed", "--seed=10"})
    void loadsExactCountWithCompleteProfiles(String option) {
        int expected = option.equals("--seed") ? 120 : 10;
        AtomicLong nextId = new AtomicLong();
        when(passwords.encode("Password123!")).thenReturn("encoded-password");
        when(cities.resolveCityId(anyString())).thenReturn(1L);
        when(users.saveAndFlush(any())).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", nextId.incrementAndGet());
            return user;
        });
        runner.run(new DefaultApplicationArguments(option));
        ArgumentCaptor<UserEntity> savedUsers = ArgumentCaptor.forClass(UserEntity.class);
        ArgumentCaptor<BioEntity> savedBios = ArgumentCaptor.forClass(BioEntity.class);
        verify(users, org.mockito.Mockito.times(expected)).saveAndFlush(savedUsers.capture());
        verify(bios, org.mockito.Mockito.times(expected)).save(savedBios.capture());
        verify(profiles, org.mockito.Mockito.times(expected)).save(any());
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            ProfileCompleteness completeness = new ProfileCompleteness(
                    users, bios, factory.getValidator());
            for (int index = 0; index < expected; index++) {
                assertThat(completeness.isComplete(savedUsers.getAllValues().get(index),
                        savedBios.getAllValues().get(index))).isTrue();
                assertThat(savedUsers.getAllValues().get(index).getPasswordHash())
                        .isEqualTo("encoded-password");
            }
        }
    }

    @Test
    void generatedDataIsRepeatableVariedAndIncludesShowcaseAccounts() {
        List<SeedProfile> generated = data.generate(120);
        assertThat(generated).isEqualTo(data.generate(120));
        assertThat(generated).extracting(SeedProfile::email).doesNotHaveDuplicates();
        assertThat(generated.subList(0, 6)).extracting(SeedProfile::email).containsExactly(
                "mia@quitters.test", "jonas@quitters.test", "sara@quitters.test",
                "lena@quitters.test", "tom@quitters.test", "erik@quitters.test");
        assertThat(generated).extracting(SeedProfile::city).contains("Tallinn", "Tartu", "Narva",
                "Pärnu", "Kohtla-Järve", "Jõhvi", "Viljandi", "Rakvere", "Haapsalu", "Kuressaare");
        assertThat(generated.stream().map(SeedProfile::struggles).distinct().count())
                .isGreaterThan(20);
    }
}
