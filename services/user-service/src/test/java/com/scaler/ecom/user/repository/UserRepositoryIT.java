package com.scaler.ecom.user.repository;

import com.scaler.ecom.user.domain.Role;
import com.scaler.ecom.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs Flyway migrations against real MySQL and verifies the schema matches the entity. Needs Docker. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class UserRepositoryIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Autowired UserRepository repository;

    @Test
    void savesUserWithTimestampsAndFindsByEmailIgnoringCase() {
        User saved = repository.saveAndFlush(new User("bob@example.com", "hash", "Bob", Role.CUSTOMER));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(repository.findByEmailIgnoreCase("BOB@example.com")).isPresent();
        assertThat(repository.existsByEmailIgnoreCase("bob@EXAMPLE.com")).isTrue();
    }

    @Test
    void uniqueEmailIsEnforcedByDatabase() {
        repository.saveAndFlush(new User("carol@example.com", "hash", "Carol", Role.CUSTOMER));

        assertThatThrownBy(() -> repository.saveAndFlush(new User("carol@example.com", "hash2", "Carol 2", Role.CUSTOMER)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
