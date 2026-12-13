package com.chamodya.incident_management.incident;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentStatusTest {

    @ParameterizedTest(name = "{0} -> {1} is allowed")
    @CsvSource({
            "OPEN, IN_PROGRESS",
            "IN_PROGRESS, RESOLVED",
            "IN_PROGRESS, OPEN",
            "RESOLVED, CLOSED",
            "RESOLVED, IN_PROGRESS"
    })
    void allowsLegalMoves(IncidentStatus from, IncidentStatus to) {
        assertThat(from.canMoveTo(to)).isTrue();
    }

    @ParameterizedTest(name = "{0} -> {1} is rejected")
    @CsvSource({
            "OPEN, OPEN",
            "OPEN, RESOLVED",
            "OPEN, CLOSED",
            "IN_PROGRESS, IN_PROGRESS",
            "IN_PROGRESS, CLOSED",
            "RESOLVED, OPEN",
            "RESOLVED, RESOLVED",
            "CLOSED, OPEN",
            "CLOSED, IN_PROGRESS",
            "CLOSED, RESOLVED",
            "CLOSED, CLOSED"
    })
    void rejectsIllegalMoves(IncidentStatus from, IncidentStatus to) {
        assertThat(from.canMoveTo(to)).isFalse();
    }

    @Test
    void closedIsFinal() {
        for (IncidentStatus target : IncidentStatus.values()) {
            assertThat(IncidentStatus.CLOSED.canMoveTo(target)).isFalse();
        }
    }
}