package com.dtached.smoke;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
class DevStartupTest {

    @Test
    void localSetupSeedsAccountsAndCreatesTheScoreRetryTable(@Autowired JdbcTemplate jdbc) {
        assertThat(jdbc.queryForObject("select count(*) from users where role = 'ADMIN'", Long.class))
                .isPositive();
        // Hibernate can log a DDL failure for the reserved column name and still start.
        assertThat(jdbc.queryForList("select \"key\" from staff_score_idempotency")).isEmpty();
    }
}
