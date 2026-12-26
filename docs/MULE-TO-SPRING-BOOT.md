# MuleSoft to Spring Boot Conversion Notes

| Mule component / behavior | Spring Boot replacement |
|---|---|
| Mule Scheduler | Spring `@Scheduled` |
| Snowflake Select/Insert | Snowflake JDBC through `JdbcTemplate` |
| DataWeave eligibility transform | `EligibilityService` |
| Choice duplicate check | `LoanProcessingService` + repository query |
| Scatter-Gather notification routes | Separate notification channel methods |
| Email Connector | `JavaMailSender` |
| Amazon SNS Connector | AWS SDK v2 `SnsClient` |
| HTTP Request / UltraMsg | Spring `RestClient` |
| EMAIL_HISTORY insert | `LoanRepository.insertEmailHistory` |
| Mule logger | SLF4J |

The scheduler is deliberately disabled by default, matching the source project's safety gate. The REST process endpoint is a controlled manual trigger.

The source Mule flow contains a questionable duplicate-offer condition that reads the first OFFER_ID even when the query can return no rows. The Spring implementation uses an explicit Optional result: present means duplicate; empty means create.

Notification providers are feature-flagged. Email history records SENT, FAILED, or SKIPPED based on the email channel; SMS/WhatsApp outcomes are logged separately. Validate the EMAIL_HISTORY timestamp column against the actual Snowflake table before running.
