package com.request2w1n.core.services;

import static org.junit.jupiter.api.Assertions.*;

import com.request2w1n.core.dto.UserCreateDto;
import com.request2w1n.core.exception.ApiException;
import com.request2w1n.core.repositorues.RankedTicketRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:unavailable;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.datasource.username=sa",
            "spring.datasource.password="
        })
@ActiveProfiles("competitive-test")
class RankedUnavailableTest {
    @Autowired RankedQueueService queue;
    @Autowired AuthService auth;
    @Autowired RankedTicketRepository tickets;

    @Test
    void missingGameModuleDoesNotCreateFakeRoomsOrMatches() {
        Long id =
                auth.signUpByEmail(new UserCreateDto("no-game@example.test", "StrongTest123!"))
                        .getId();
        assertFalse(queue.state(id).available());
        assertEquals("IDLE", queue.state(id).status());
        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ApiException.class, () -> queue.search(id)).getStatus());
        assertEquals(0, tickets.count());
    }
}
