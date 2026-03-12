package com.dtached.dtached;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Disabled("Flyway migrations use PostgreSQL-specific syntax (ON CONFLICT) — needs Testcontainers for real integration test")
class DtachedappApplicationTests {

    @Test
    void contextLoads() {
    }

}

