package com.quitters.seed;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.location.CityService;
import com.quitters.profile.ProfileEntity;
import com.quitters.profile.ProfileRepository;
import com.quitters.seed.SeedProfiles.SeedProfile;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Opt-in, atomic loader; never adds demo accounts to an existing user database. */
@Component
public class SeedRunner implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(SeedRunner.class);
    private final UserRepository users;
    private final ProfileRepository profiles;
    private final BioRepository bios;
    private final CityService cities;
    private final PasswordEncoder passwords;
    private final SeedProfiles seedProfiles;

    public SeedRunner(UserRepository users, ProfileRepository profiles, BioRepository bios,
            CityService cities, PasswordEncoder passwords, SeedProfiles seedProfiles) {
        this.users = users;
        this.profiles = profiles;
        this.bios = bios;
        this.cities = cities;
        this.passwords = passwords;
        this.seedProfiles = seedProfiles;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!args.containsOption("seed")) {
            return;
        }
        List<String> values = args.getOptionValues("seed");
        int count = 120;
        if (values.size() > 1) {
            throw new IllegalArgumentException("Use --seed or --seed=N only once");
        }
        if (!values.isEmpty()) {
            try {
                count = Integer.parseInt(values.getFirst());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Seed count must be an integer of at least 6", e);
            }
        }
        if (count < 6) {
            throw new IllegalArgumentException("Seed count must be at least 6 (the demo accounts)");
        }
        if (users.count() != 0) {
            LOG.info("Skipping demo seed: the users table is not empty");
            return;
        }
        String passwordHash = passwords.encode("Password123!");
        for (SeedProfile seed : seedProfiles.generate(count)) {
            UserEntity user = new UserEntity(seed.email(), passwordHash);
            user.setName(seed.name());
            user = users.saveAndFlush(user);
            ProfileEntity profile = new ProfileEntity(user.getId());
            profile.setAboutMe("Hi, I'm " + seed.name() + ". Looking for an accountability buddy.");
            profile.setMyGoal("Make time for " + seed.instead().getFirst().toLowerCase(
                    java.util.Locale.ROOT).replace('_', ' ') + " every week.");
            profiles.save(profile);
            BioEntity bio = new BioEntity(user.getId());
            bio.setCityId(cities.resolveCityId(seed.city()));
            bio.setStruggles(seed.struggles().toArray(String[]::new));
            bio.setBeaten(seed.beaten().toArray(String[]::new));
            bio.setInstead(seed.instead().toArray(String[]::new));
            bio.setChronotype(seed.chronotype());
            bio.setCheckInStyles(seed.checkInStyles().toArray(String[]::new));
            bio.setTone(seed.tone());
            bios.save(bio);
        }
        LOG.info("Loaded {} complete demo users", count);
    }
}
