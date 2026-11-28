package com.example.election.controller;

import com.example.election.dto.*;
import com.example.election.entity.Candidate;
import com.example.election.entity.Election;
import com.example.election.enums.ElectionStatus;
import com.example.election.repository.CandidateRepository;
import com.example.election.repository.ElectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/elections")
@RequiredArgsConstructor
public class ElectionController {

    private final ElectionRepository electionRepository;
    private final CandidateRepository candidateRepository;

    // ---------- helpers ----------

    private Election findElection(Long id) {
        return electionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Election not found"));
    }

    private Candidate findCandidate(Long electionId, Long candidateId) {
        return candidateRepository.findById(candidateId)
                .filter(c -> c.getElection() != null && electionId.equals(c.getElection().getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found"));
    }

    // once an election is opened its details and candidates are locked, so ballots cannot be altered
    private void requireUpcoming(Election election) {
        if (election.getStatus() != ElectionStatus.UPCOMING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Election can only be changed while it is UPCOMING");
        }
    }

    private void validate(CreateElectionRequest request) {
        if (request.title() == null || request.title().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title is required");
        }
        if (request.startTime() == null || request.endTime() == null
                || !request.endTime().isAfter(request.startTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after start time");
        }
    }

    private void validate(CandidateRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Candidate name is required");
        }
    }

    private CandidateResponse toResponse(Candidate c) {
        return new CandidateResponse(c.getId(), c.getName(), c.getParty());
    }

    // ---------- elections ----------

    // CREATE (ADMIN)
    @PostMapping
    public ResponseEntity<ElectionResponse> createElection(@RequestBody CreateElectionRequest request) {
        validate(request);

        Election election = new Election();
        election.setTitle(request.title());
        election.setDescription(request.description());
        election.setStartTime(request.startTime());
        election.setEndTime(request.endTime());
        election.setStatus(ElectionStatus.UPCOMING);

        Election saved = electionRepository.save(election);
        return ResponseEntity.status(HttpStatus.CREATED).body(ElectionResponse.fromEntity(saved));
    }

    // READ all (public)
    @GetMapping
    public ResponseEntity<List<ElectionResponse>> getAllElections() {
        List<ElectionResponse> elections = electionRepository.findAll()
                .stream()
                .map(ElectionResponse::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(elections);
    }

    // READ one (public)
    @GetMapping("/{id}")
    public ResponseEntity<ElectionResponse> getElection(@PathVariable Long id) {
        return ResponseEntity.ok(ElectionResponse.fromEntity(findElection(id)));
    }

    // UPDATE (ADMIN), only while UPCOMING
    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<ElectionResponse> updateElection(@PathVariable Long id,
                                                           @RequestBody CreateElectionRequest request) {
        Election election = findElection(id);
        requireUpcoming(election);
        validate(request);

        election.setTitle(request.title());
        election.setDescription(request.description());
        election.setStartTime(request.startTime());
        election.setEndTime(request.endTime());

        return ResponseEntity.ok(ElectionResponse.fromEntity(electionRepository.save(election)));
    }

    // DELETE (ADMIN), only while UPCOMING; its candidates are deleted with it
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteElection(@PathVariable Long id) {
        Election election = findElection(id);
        requireUpcoming(election);
        electionRepository.delete(election);
        return ResponseEntity.noContent().build();
    }

    // OPEN voting (ADMIN)
    @PutMapping("/{id}/open")
    @Transactional
    public ResponseEntity<ElectionResponse> openElection(@PathVariable Long id) {
        Election election = findElection(id);
        if (election.getStatus() == ElectionStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A closed election cannot be reopened");
        }
        election.setStatus(ElectionStatus.OPEN);
        return ResponseEntity.ok(ElectionResponse.fromEntity(electionRepository.save(election)));
    }

    // CLOSE voting (ADMIN)
    @PutMapping("/{id}/close")
    @Transactional
    public ResponseEntity<ElectionResponse> closeElection(@PathVariable Long id) {
        Election election = findElection(id);
        if (election.getStatus() == ElectionStatus.UPCOMING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Election has not been opened yet");
        }
        election.setStatus(ElectionStatus.CLOSED);
        return ResponseEntity.ok(ElectionResponse.fromEntity(electionRepository.save(election)));
    }

    // ---------- candidates ----------

    // CREATE (ADMIN), only while the election is UPCOMING
    @PostMapping("/{electionId}/candidates")
    @Transactional
    public ResponseEntity<CandidateResponse> addCandidate(@PathVariable Long electionId,
                                                          @RequestBody CandidateRequest request) {
        validate(request);
        Election election = findElection(electionId);
        requireUpcoming(election);

        Candidate candidate = new Candidate();
        candidate.setName(request.name());
        candidate.setParty(request.party());
        candidate.setElection(election);

        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(candidateRepository.save(candidate)));
    }

    // READ all of an election (public)
    @GetMapping("/{electionId}/candidates")
    public ResponseEntity<List<CandidateResponse>> getCandidates(@PathVariable Long electionId) {
        List<CandidateResponse> candidates = candidateRepository.findByElectionId(electionId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(candidates);
    }

    // UPDATE (ADMIN), only while UPCOMING
    @PutMapping("/{electionId}/candidates/{candidateId}")
    @Transactional
    public ResponseEntity<CandidateResponse> updateCandidate(@PathVariable Long electionId,
                                                             @PathVariable Long candidateId,
                                                             @RequestBody CandidateRequest request) {
        Election election = findElection(electionId);
        Candidate candidate = findCandidate(electionId, candidateId);
        requireUpcoming(election);
        validate(request);

        candidate.setName(request.name());
        candidate.setParty(request.party());
        return ResponseEntity.ok(toResponse(candidateRepository.save(candidate)));
    }

    // DELETE (ADMIN), only while UPCOMING
    @DeleteMapping("/{electionId}/candidates/{candidateId}")
    @Transactional
    public ResponseEntity<Void> deleteCandidate(@PathVariable Long electionId,
                                                @PathVariable Long candidateId) {
        Election election = findElection(electionId);
        Candidate candidate = findCandidate(electionId, candidateId);
        requireUpcoming(election);

        candidateRepository.delete(candidate);
        return ResponseEntity.noContent().build();
    }
}