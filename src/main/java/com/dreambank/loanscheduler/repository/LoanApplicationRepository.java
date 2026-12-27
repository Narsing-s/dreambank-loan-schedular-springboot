package com.dreambank.loanscheduler.repository;

import com.dreambank.loanscheduler.model.LoanApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class LoanApplicationRepository {
    private final JdbcTemplate jdbc;

    public LoanApplicationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<LoanApplication> MAPPER = (rs, row) -> new LoanApplication(
            rs.getString("APPLICATION_ID"), rs.getString("OFFER_ID"), rs.getString("ACCOUNTNUMBER"),
            rs.getObject("CUSTOMERID") == null ? null : rs.getLong("CUSTOMERID"),
            rs.getString("LOAN_TYPE"), rs.getBigDecimal("REQUESTED_AMOUNT"), rs.getString("STATUS"),
            rs.getTimestamp("SUBMITTED_AT") == null ? null : rs.getTimestamp("SUBMITTED_AT").toLocalDateTime(),
            rs.getTimestamp("DECIDED_AT") == null ? null : rs.getTimestamp("DECIDED_AT").toLocalDateTime(),
            rs.getString("DECIDED_BY"), rs.getString("DECISION_NOTE"),
            rs.getTimestamp("ACCEPTED_AT") == null ? null : rs.getTimestamp("ACCEPTED_AT").toLocalDateTime(),
            rs.getTimestamp("DISBURSED_AT") == null ? null : rs.getTimestamp("DISBURSED_AT").toLocalDateTime(),
            rs.getString("DISBURSEMENT_REFERENCE"));

    public record ActiveOffer(String offerId, String accountNumber, Long customerId,
                              String loanType, BigDecimal offerAmount) {}

    public Optional<ActiveOffer> findActiveOffer(String offerId) {
        return jdbc.query("""
                SELECT OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE, OFFER_AMOUNT
                FROM LOAN_OFFERS
                WHERE OFFER_ID = ? AND STATUS = 'ACTIVE'
                QUALIFY ROW_NUMBER() OVER (ORDER BY CREATED_AT DESC) = 1
                """, (rs, row) -> new ActiveOffer(rs.getString("OFFER_ID"),
                rs.getString("ACCOUNTNUMBER"), rs.getLong("CUSTOMERID"),
                rs.getString("LOAN_TYPE"), rs.getBigDecimal("OFFER_AMOUNT")), offerId)
                .stream().findFirst();
    }

    public boolean hasOpenApplication(String offerId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM LOAN_APPLICATIONS
                WHERE OFFER_ID = ? AND STATUS IN ('SUBMITTED', 'APPROVED', 'ACCEPTED')
                """, Integer.class, offerId);
        return count != null && count > 0;
    }

    public void insert(LoanApplication application) {
        jdbc.update("""
                INSERT INTO LOAN_APPLICATIONS
                (APPLICATION_ID, OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE,
                 REQUESTED_AMOUNT, STATUS, SUBMITTED_AT, CREATED_AT, UPDATED_AT)
                VALUES (?, ?, ?, ?, ?, ?, 'SUBMITTED', CURRENT_TIMESTAMP(),
                        CURRENT_TIMESTAMP(), CURRENT_TIMESTAMP())
                """, application.applicationId(), application.offerId(), application.accountNumber(),
                application.customerId(), application.loanType(), application.requestedAmount());
    }

    public Optional<LoanApplication> findById(String applicationId) {
        return jdbc.query("""
                SELECT * FROM LOAN_APPLICATIONS WHERE APPLICATION_ID = ?
                """, MAPPER, applicationId).stream().findFirst();
    }

    public List<LoanApplication> findAll(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return jdbc.query("SELECT * FROM LOAN_APPLICATIONS ORDER BY SUBMITTED_AT DESC", MAPPER);
        }
        return jdbc.query("""
                SELECT * FROM LOAN_APPLICATIONS
                WHERE ACCOUNTNUMBER = ? ORDER BY SUBMITTED_AT DESC
                """, MAPPER, accountNumber);
    }

    public int decide(String applicationId, String decision, String reviewer, String note) {
        return jdbc.update("""
                UPDATE LOAN_APPLICATIONS
                SET STATUS = ?, DECIDED_AT = CURRENT_TIMESTAMP(), DECIDED_BY = ?,
                    DECISION_NOTE = ?, UPDATED_AT = CURRENT_TIMESTAMP()
                WHERE APPLICATION_ID = ? AND STATUS = 'SUBMITTED'
                """, decision, reviewer, note, applicationId);
    }

    public int accept(String applicationId) {
        return jdbc.update("""
                UPDATE LOAN_APPLICATIONS
                SET STATUS = 'ACCEPTED', ACCEPTED_AT = CURRENT_TIMESTAMP(),
                    UPDATED_AT = CURRENT_TIMESTAMP()
                WHERE APPLICATION_ID = ? AND STATUS = 'APPROVED'
                """, applicationId);
    }
}
