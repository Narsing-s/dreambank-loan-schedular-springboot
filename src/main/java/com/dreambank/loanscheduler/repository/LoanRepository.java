package com.dreambank.loanscheduler.repository;

import com.dreambank.loanscheduler.model.Customer;
import com.dreambank.loanscheduler.model.LoanOffer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class LoanRepository {
    private final JdbcTemplate jdbc;

    public LoanRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Customer> CUSTOMER_MAPPER = (rs, row) -> new Customer(
            rs.getLong("CUSTOMER_ID"), rs.getString("FULLNAME"), rs.getString("ACCOUNTNUMBER"),
            rs.getString("EMAIL"), rs.getString("MOBILENUMBER"), rs.getString("BANKNAME"),
            rs.getBigDecimal("BALANCE") == null ? BigDecimal.ZERO : rs.getBigDecimal("BALANCE"));

    private static final RowMapper<LoanOffer> OFFER_MAPPER = (rs, row) -> new LoanOffer(
            rs.getString("OFFER_ID"), rs.getString("ACCOUNTNUMBER"), rs.getLong("CUSTOMERID"),
            null, null, null, null, rs.getString("LOAN_TYPE"), rs.getBigDecimal("OFFER_AMOUNT"),
            rs.getBigDecimal("INTEREST_RATE"), rs.getInt("TENURE"), rs.getString("STATUS"),
            rs.getTimestamp("CREATED_AT") == null ? null : rs.getTimestamp("CREATED_AT").toLocalDateTime(),
            rs.getTimestamp("EXPIRE_DATE") == null ? null : rs.getTimestamp("EXPIRE_DATE").toLocalDateTime());

    public List<Customer> findActiveCustomers() {
        return jdbc.query("""
                SELECT CUSTOMER_ID, FULLNAME, ACCOUNTNUMBER, EMAIL, MOBILENUMBER, BANKNAME, BALANCE
                FROM BANK_CUSTOMER_DATA WHERE STATUS = 'ACTIVE'
                """, CUSTOMER_MAPPER);
    }

    public Optional<Customer> findCustomerByAccountNumber(String accountNumber) {
        return jdbc.query("""
                SELECT CUSTOMER_ID, FULLNAME, ACCOUNTNUMBER, EMAIL, MOBILENUMBER, BANKNAME, BALANCE
                FROM BANK_CUSTOMER_DATA
                WHERE ACCOUNTNUMBER = ?
                """, CUSTOMER_MAPPER, accountNumber).stream().findFirst();
    }

    public Optional<LoanOffer> findActiveOffer(String accountNumber, String loanType) {
        return jdbc.query("""
                SELECT OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE, OFFER_AMOUNT,
                       INTEREST_RATE, TENURE, STATUS, CREATED_AT, EXPIRE_DATE
                FROM LOAN_OFFERS
                WHERE ACCOUNTNUMBER = ? AND LOAN_TYPE = ? AND STATUS = 'ACTIVE'
                QUALIFY ROW_NUMBER() OVER (ORDER BY CREATED_AT DESC) = 1
                """, OFFER_MAPPER, accountNumber, loanType).stream().findFirst();
    }

    public void insertOffer(LoanOffer offer) {
        jdbc.update("""
                INSERT INTO LOAN_OFFERS
                (OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE, OFFER_AMOUNT, INTEREST_RATE,
                 TENURE, STATUS, CREATED_AT, EXPIRE_DATE)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP(),
                        DATEADD(MONTH, 1, CURRENT_TIMESTAMP()))
                """, offer.offerId(), offer.accountNumber(), offer.customerId(), offer.loanType(),
                offer.offerAmount(), offer.interestRate(), offer.tenure());
    }

    public List<LoanOffer> findOffers(String accountNumber, String status) {
        StringBuilder sql = new StringBuilder("""
                SELECT OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE, OFFER_AMOUNT,
                       INTEREST_RATE, TENURE, STATUS, CREATED_AT, EXPIRE_DATE
                FROM LOAN_OFFERS WHERE 1 = 1
                """);
        java.util.List<Object> parameters = new java.util.ArrayList<>();
        if (accountNumber != null && !accountNumber.isBlank()) {
            sql.append(" AND ACCOUNTNUMBER = ?");
            parameters.add(accountNumber);
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND STATUS = ?");
            parameters.add(status);
        }
        sql.append(" ORDER BY CREATED_AT DESC");
        return jdbc.query(sql.toString(), OFFER_MAPPER, parameters.toArray());
    }

    public List<com.dreambank.loanscheduler.model.DailyEmailRecipient> findActiveEmailRecipients() {
        return jdbc.query("""
                SELECT c.CUSTOMER_ID, c.FULLNAME, c.ACCOUNTNUMBER, c.EMAIL, c.MOBILENUMBER,
                       c.BANKNAME, c.BALANCE, o.OFFER_ID, o.CUSTOMERID, o.LOAN_TYPE,
                       o.OFFER_AMOUNT, o.INTEREST_RATE, o.TENURE, o.STATUS, o.CREATED_AT, o.EXPIRE_DATE
                FROM LOAN_OFFERS o
                INNER JOIN BANK_CUSTOMER_DATA c ON c.ACCOUNTNUMBER = o.ACCOUNTNUMBER
                WHERE o.STATUS = 'ACTIVE' AND c.STATUS = 'ACTIVE'
                  AND c.EMAIL IS NOT NULL AND TRIM(c.EMAIL) <> ''
                ORDER BY c.FULLNAME, o.CREATED_AT DESC
                """, (rs, row) -> new com.dreambank.loanscheduler.model.DailyEmailRecipient(
                CUSTOMER_MAPPER.mapRow(rs, row), OFFER_MAPPER.mapRow(rs, row)));
    }

    public boolean hasEmailAttempt(String accountNumber, String email, String subject) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM EMAIL_HISTORY
                WHERE ACCOUNTNUMBER = ? AND EMAIL = ? AND SUBJECT = ?
                  AND STATUS IN ('PROCESSING', 'SENT')
                """, Integer.class, accountNumber, email, subject);
        return count != null && count > 0;
    }

    public void updateEmailHistoryStatus(String accountNumber, String email, String subject, String status) {
        jdbc.update("""
                UPDATE EMAIL_HISTORY SET STATUS = ?
                WHERE ACCOUNTNUMBER = ? AND EMAIL = ? AND SUBJECT = ? AND STATUS = 'PROCESSING'
                """, status, accountNumber, email, subject);
    }

    public void insertEmailHistory(String emailId, String accountNumber, String email, String subject, String status) {
        jdbc.update("""
                INSERT INTO EMAIL_HISTORY
                VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP())
                """, emailId, accountNumber, email, subject, status);
    }
}
