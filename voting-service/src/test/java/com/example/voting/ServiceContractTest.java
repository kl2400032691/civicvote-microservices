package com.example.voting;

import com.example.voting.client.ElectionClient;
import com.example.voting.client.ResultClient;
import com.example.voting.entity.Ballot;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceContractTest {

    private static List<String> fieldsOf(Class<?> record) {
        return Arrays.stream(record.getRecordComponents()).map(RecordComponent::getName).toList();
    }

    @Test
    void electionServiceMustReturnTheseFieldsForAnElection() {
        assertThat(fieldsOf(ElectionClient.ElectionInfo.class))
                .containsExactlyInAnyOrder("id", "title", "description", "status");
    }

    @Test
    void electionServiceMustReturnTheseFieldsForACandidate() {
        assertThat(fieldsOf(ElectionClient.CandidateInfo.class))
                .containsExactlyInAnyOrder("id", "name", "party");
    }

    @Test
    void resultServiceMustAcceptTheseFieldsForABallot() {
        assertThat(fieldsOf(ResultClient.BallotNotification.class))
                .containsExactlyInAnyOrder("ballotId", "electionId", "candidateId");
    }

    @Test
    void ballotsCarryNoVoterIdentityByDesign() {
        assertThat(Arrays.stream(Ballot.class.getDeclaredFields()).map(Field::getName).map(String::toLowerCase))
                .noneMatch(name -> name.contains("voter") || name.contains("user"));
        assertThat(fieldsOf(ResultClient.BallotNotification.class))
                .noneMatch(name -> name.toLowerCase().contains("voter") || name.toLowerCase().contains("user"));
    }
}