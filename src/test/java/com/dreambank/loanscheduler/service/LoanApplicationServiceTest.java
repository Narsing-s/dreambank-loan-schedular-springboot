package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.model.LoanApplication;
import com.dreambank.loanscheduler.model.LoanApplicationRequest;
import com.dreambank.loanscheduler.repository.LoanApplicationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LoanApplicationServiceTest {
    private final LoanApplicationRepository repository = mock(LoanApplicationRepository.class);
    private final LoanApplicationService service = new LoanApplicationService(repository);

    @Test
    void submitsApplicationAgainstActiveOfferWithinOfferLimit() {
        when(repository.findActiveOffer("OFF-1")).thenReturn(Optional.of(
                new LoanApplicationRepository.ActiveOffer("OFF-1", "ACC-1", 10L, "CAR LOAN",
                        new BigDecimal("1000000"))));
        when(repository.hasOpenApplication("OFF-1")).thenReturn(false);
        when(repository.findById(any())).thenAnswer(invocation -> Optional.of(
                new LoanApplication(invocation.getArgument(0), "OFF-1", "ACC-1", 10L, "CAR LOAN",
                        new BigDecimal("500000"), "SUBMITTED", null, null, null, null, null, null, null)));

        var result = service.submit(new LoanApplicationRequest("OFF-1", new BigDecimal("500000")));

        assertThat(result.status()).isEqualTo("SUBMITTED");
        assertThat(result.requestedAmount()).isEqualByComparingTo("500000");
        verify(repository).insert(any(LoanApplication.class));
    }

    @Test
    void rejectsRequestedAmountAboveOfferLimit() {
        when(repository.findActiveOffer("OFF-1")).thenReturn(Optional.of(
                new LoanApplicationRepository.ActiveOffer("OFF-1", "ACC-1", 10L, "CAR LOAN",
                        new BigDecimal("1000000"))));

        assertThatThrownBy(() -> service.submit(new LoanApplicationRequest("OFF-1",
                new BigDecimal("1000000.01")))).isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).insert(any());
    }

    @Test
    void rejectsDuplicateOpenApplication() {
        when(repository.findActiveOffer("OFF-1")).thenReturn(Optional.of(
                new LoanApplicationRepository.ActiveOffer("OFF-1", "ACC-1", 10L, "CAR LOAN",
                        new BigDecimal("1000000"))));
        when(repository.hasOpenApplication("OFF-1")).thenReturn(true);

        assertThatThrownBy(() -> service.submit(new LoanApplicationRequest("OFF-1",
                new BigDecimal("100000")))).isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).insert(any());
    }

    @Test
    void requiresReasonForRejection() {
        assertThatThrownBy(() -> service.decide("APP-1", "REJECTED", "admin", " "))
                .isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).decide(any(), any(), any(), any());
    }

    @Test
    void allowsOnlySupportedDecisionValues() {
        assertThatThrownBy(() -> service.decide("APP-1", "PENDING", "admin", null))
                .isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).decide(any(), any(), any(), any());
    }

    @Test
    void reportsConflictWhenStateTransitionDoesNotMatchCurrentStatus() {
        when(repository.decide("APP-1", "APPROVED", "admin", null)).thenReturn(0);

        assertThatThrownBy(() -> service.decide("APP-1", "APPROVED", "admin", null))
                .isInstanceOf(ResponseStatusException.class);
    }
}
