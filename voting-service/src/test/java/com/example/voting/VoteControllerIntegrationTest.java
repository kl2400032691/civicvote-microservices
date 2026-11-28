package com.example.voting;

import com.example.voting.client.ElectionClient;
import com.example.voting.client.ResultClient;
import com.example.voting.repository.BallotRepository;
import com.example.voting.repository.VoterRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VoteControllerIntegrationTest {

    private static final String VOTE = "{\"electionId\":1,\"candidateId\":10}";

    @Autowired MockMvc mockMvc;
    @Autowired VoterRecordRepository voterRecordRepository;
    @Autowired BallotRepository ballotRepository;

    // the other services are not running during tests
    @MockitoBean ElectionClient electionClient;
    @MockitoBean ResultClient resultClient;

    @BeforeEach
    void cleanDatabase() {
        voterRecordRepository.deleteAll();
        ballotRepository.deleteAll();
    }

    private ResultActions vote(String token, String body) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/votes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    // ---------- positive cases ----------

    @Test
    void voterCanVote() throws Exception {
        vote(JwtTestUtil.token("voter1", "VOTER"), VOTE)
                .andExpect(status().isCreated())
                .andExpect(content().string("Vote cast successfully"));

        assertThat(ballotRepository.count()).isEqualTo(1);
        assertThat(voterRecordRepository.count()).isEqualTo(1);
    }

    @Test
    void differentVotersCanBothVote() throws Exception {
        vote(JwtTestUtil.token("voter1", "VOTER"), VOTE).andExpect(status().isCreated());
        vote(JwtTestUtil.token("voter2", "VOTER"), VOTE).andExpect(status().isCreated());

        assertThat(ballotRepository.count()).isEqualTo(2);
    }

    @Test
    void statusEndpointShowsWhetherTheVoterHasVoted() throws Exception {
        String token = JwtTestUtil.token("voter1", "VOTER");

        mockMvc.perform(get("/api/votes/status/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voted").value(false));

        vote(token, VOTE).andExpect(status().isCreated());

        mockMvc.perform(get("/api/votes/status/1").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.voted").value(true));
    }

    @Test
    void storedVoterRecordDoesNotContainTheUsername() throws Exception {
        vote(JwtTestUtil.token("voter1", "VOTER"), VOTE).andExpect(status().isCreated());

        String storedHash = voterRecordRepository.findAll().get(0).getVoterHash();
        assertThat(storedHash).doesNotContain("voter1");
    }

    // ---------- negative cases: one vote per user ----------

    @Test
    void secondVoteIsRejectedWith409() throws Exception {
        String token = JwtTestUtil.token("voter1", "VOTER");

        vote(token, VOTE).andExpect(status().isCreated());
        vote(token, VOTE)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You have already voted in this election"));

        assertThat(ballotRepository.count()).isEqualTo(1);
    }

    // ---------- negative cases: security ----------

    @Test
    void missingTokenIsRejectedWith401() throws Exception {
        vote(null, VOTE).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejectedWith401() throws Exception {
        vote(JwtTestUtil.expiredToken("voter1", "VOTER"), VOTE).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejectedWith401() throws Exception {
        vote(JwtTestUtil.forgedToken("voter1", "VOTER"), VOTE).andExpect(status().isUnauthorized());
    }

    @Test
    void garbageTokenIsRejectedWith401() throws Exception {
        vote("not-a-real-token", VOTE).andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotVote() throws Exception {
        vote(JwtTestUtil.token("admin1", "ADMIN"), VOTE).andExpect(status().isForbidden());
        assertThat(ballotRepository.count()).isZero();
    }

    // ---------- negative cases: validation and business rules ----------

    @Test
    void malformedBodyReturns400() throws Exception {
        vote(JwtTestUtil.token("voter1", "VOTER"), "{bad json").andExpect(status().isBadRequest());
    }

    @Test
    void missingCandidateReturns400() throws Exception {
        vote(JwtTestUtil.token("voter1", "VOTER"), "{\"electionId\":1}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void closedElectionReturns400AndSavesNothing() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Election is not open for voting"))
                .when(electionClient).validate(1L, 10L);

        vote(JwtTestUtil.token("voter1", "VOTER"), VOTE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Election is not open for voting"));

        assertThat(ballotRepository.count()).isZero();
        assertThat(voterRecordRepository.count()).isZero();
    }

    @Test
    void unknownElectionReturns404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Election not found"))
                .when(electionClient).validate(1L, 10L);

        vote(JwtTestUtil.token("voter1", "VOTER"), VOTE).andExpect(status().isNotFound());
    }
}