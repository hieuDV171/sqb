package com.frozenheart.backend.bootstrap;

import com.frozenheart.backend.shared.initialization.DataInitializationService;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    private final DataInitializationService initialization;

    @Override
    public void run(String @NonNull ... args) {
        initialization.initialize();
    }
}
