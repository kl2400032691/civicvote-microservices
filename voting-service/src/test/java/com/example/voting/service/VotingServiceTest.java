package com.example.voting.service;

import com.example.voting.client.ElectionClient;
import com.example.voting.entity.Ballot;
import com.example.voting.entity.VoterRecord;
import com.example.voting.repository.BallotRepository;
import com.example.voting.repository.VoterRecordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VotingServiceTest {

    @Mock VoterRecordRepository voterRecordRepository;
    @Mock BallotRepository ballotRepository;
    @Mock VoterHasher voterHasher;
    @Mock ElectionClient electionClient;
    @Mock TransactionTemplate transactionTemplate;
    @Mock BallotNotifier ballotNotifier;

    @InjectMocks VotingService votingService;

    // run the "transaction" body directly, no real database needed
    private void runTransactionsInline() {
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    private void voterHasNotVotedYet() {
        when(voterHasher.hash("alice", 1L)).thenReturn("hash-1");
        when(voterRecordRepository.existsByElectionIdAndVoterHash(1L, "hash-1")).thenReturn(false);
    }

    @Test
    void validVoteSavesVoterRecordAndAnonymousBallot() {
        voterHasNotVotedYet();
        when(ballotRepository.save(any(Ballot.class))).thenAnswer(i -> i.getArgument(0));
        runTransactionsInline();

        votingService.castVote("alice", 1L, 10L);

        verify(electionClient).validate(1L, 10L);

        ArgumentCaptor<VoterRecord> voter = ArgumentCaptor.forClass(VoterRecord.class);
        verify(voterRecordRepository).saveAndFlush(voter.capture());
        assertThat(voter.getValue().getVoterHash()).isEqualTo("hash-1");
        assertThat(voter.getValue().getElectionId()).isEqualTo(1L);

        ArgumentCaptor<Ballot> ballot = ArgumentCaptor.forClass(Ballot.class);
        verify(ballotRepository).save(ballot.capture());
        assertThat(ballot.getValue().getCandidateId()).isEqualTo(10L);

        verify(ballotNotifier).notifyBallot(any(Ballot.class));
    }

    @Test
    void secondVoteInTheSameElectionIsRejected() {
        when(voterHasher.hash("alice", 1L)).thenReturn("hash-1");
        when(voterRecordRepository.existsByElectionIdAndVoterHash(1L, "hash-1")).thenReturn(true);

        assertThatThrownBy(() -> votingService.castVote("alice", 1L, 10L))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        verifyNoInteractions(ballotRepository, ballotNotifier);
    }

    @Test
    void voteIsRejectedWhenTheElectionIsNotOpen() {
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Election is not open for voting"))
                .when(electionClient).validate(1L, 10L);

        assertThatThrownBy(() -> votingService.castVote("alice", 1L, 10L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("not open");

        verifyNoInteractions(voterRecordRepository, ballotRepository, ballotNotifier);
    }

    @Test
    void simultaneousDuplicateIsStoppedByTheUniqueConstraint() {
        voterHasNotVotedYet();
        when(voterRecordRepository.saveAndFlush(any(VoterRecord.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));
        runTransactionsInline();

        assertThatThrownBy(() -> votingService.castVote("alice", 1L, 10L))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        verify(ballotRepository, never()).save(any());
        verifyNoInteractions(ballotNotifier);
    }

    @Test
    void voteStaysSavedWhenTheResultServiceIsDown() {
        voterHasNotVotedYet();
        when(ballotRepository.save(any(Ballot.class))).thenAnswer(i -> i.getArgument(0));
        runTransactionsInline();
        doThrow(new RuntimeException("result-service down")).when(ballotNotifier).notifyBallot(any());

        assertThatCode(() -> votingService.castVote("alice", 1L, 10L)).doesNotThrowAnyException();

        verify(ballotRepository).save(any(Ballot.class));
    }
}