package com.example.voting.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class VoterHasherTest {

    private VoterHasher hasher;

    @BeforeEach
    void setUp() {
        hasher = new VoterHasher();
        ReflectionTestUtils.setField(hasher, "secret", "unit_test_secret");
    }

    @Test
    void sameVoterAndElectionGiveTheSameHash() {
        assertThat(hasher.hash("alice", 1L)).isEqualTo(hasher.hash("alice", 1L));
    }

    @Test
    void differentElectionGivesADifferentHash() {
        assertThat(hasher.hash("alice", 1L)).isNotEqualTo(hasher.hash("alice", 2L));
    }

    @Test
    void differentVoterGivesADifferentHash() {
        assertThat(hasher.hash("alice", 1L)).isNotEqualTo(hasher.hash("bob", 1L));
    }

    @Test
    void hashIsHexAndDoesNotRevealTheUsername() {
        assertThat(hasher.hash("alice", 1L)).hasSize(64).matches("[0-9a-f]+").doesNotContain("alice");
    }
}