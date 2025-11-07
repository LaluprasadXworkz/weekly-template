package com.xworkz.weelytemplate.service;

import com.xworkz.weelytemplate.configuration.ElasticEmailProperties;
import com.xworkz.weelytemplate.repo.EmailRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.*;
import java.util.concurrent.CompletableFuture;

@Service
public class BulkEmailService {

    @Autowired
    private EmailRepository emailRepository;

    @Autowired
    private ElasticEmailProperties elasticEmailProperties;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private TemplateEngine templateEngine;

    private static final String SEND_EMAIL_ENDPOINT = "/emails/transactional";

    public String sentBulkEmailToOldDatabase(String subject, String emailBody, String imageUrl, String links) {
        try {
            List<String> emails = getUniqueEmailsFromRepository();

            if (emails.isEmpty()) {
                return "No email addresses found in repository";
            }

            EmailSendResult result = sendBulkEmailWithTracking(emails, subject, emailBody, imageUrl, links);

            return String.format("Email sending completed! Total Unique: %d, Success: %d, Failed: %d",
                    result.getTotal(), result.getSuccessCount(), result.getFailureCount());

        } catch (Exception e) {
            System.err.println("Error in bulk email process: " + e.getMessage());
            return "Error: " + e.getMessage();
        }
    }

    private List<String> getUniqueEmailsFromRepository() {
        List<String> allEmails = emailRepository.findAllActiveEmails();

        if (allEmails.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> uniqueEmails = new LinkedHashSet<>();
        for (String email : allEmails) {
            if (email != null && !email.trim().isEmpty() && isValidEmail(email.trim().toLowerCase())) {
                uniqueEmails.add(email.trim().toLowerCase());
            }
        }

        return new ArrayList<>(uniqueEmails);
    }

    private boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        String emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
        return email.matches(emailRegex);
    }

    private EmailSendResult sendBulkEmailWithTracking(List<String> emails, String subject, String body, String imageUrl, String links) {
        EmailSendResult result = new EmailSendResult();
        result.setTotal(emails.size());

        // Prepare common HTML content for all emails with the provided image URL
        String htmlContent = prepareEmailContent(body, imageUrl, links);

        Set<String> sentEmails = new HashSet<>();

        for (int i = 0; i < emails.size(); i++) {
            String email = emails.get(i);

            if (sentEmails.contains(email.toLowerCase())) {
                System.err.println("Skipping duplicate in current batch: " + email);
                result.incrementFailureCount();
                continue;
            }

            sentEmails.add(email.toLowerCase());
            boolean sentSuccessfully = false;

            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    sendSingleEmail(email, subject, htmlContent);
                    sentSuccessfully = true;
                    result.incrementSuccessCount();
                    break;

                } catch (Exception e) {
                    System.err.println("Attempt " + attempt + " failed for " + email + ": " + e.getMessage());

                    if (attempt == 2) {
                        result.incrementFailureCount();
                        System.err.println("Failed to send to: " + email + " after 2 attempts");
                    } else {
                        try {
                            Thread.sleep(1000);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }

            if (i < emails.size() - 1) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        return result;
    }

    private String prepareEmailContent(String body, String imageUrl, String links) {
        Context context = new Context();
        String mailtext = body != null ? body.replaceAll("\n", "<br>") : "<h1>Welcome to X-workz!</h1>";
        context.setVariable("emailBody", mailtext);
        context.setVariable("imageName", "Weekly Template");
        context.setVariable("links", links != null ? links : "");

        // Use the provided image URL
        context.setVariable("imageUrl", imageUrl);

        return templateEngine.process("email-template", context);
    }

    private void sendSingleEmail(String toEmail, String subject, String htmlContent) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-ElasticEmail-ApiKey", elasticEmailProperties.getApikey());

        // Create the complete request payload
        String requestBody = createEmailPayload(toEmail, subject, htmlContent);

        HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

        String apiUrl = elasticEmailProperties.getBaseurl() + SEND_EMAIL_ENDPOINT;
        ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.POST, entity, String.class);

        if (response.getStatusCode() == HttpStatus.OK || response.getStatusCode() == HttpStatus.ACCEPTED) {
            System.out.println(toEmail);
        } else {
            System.err.println("❌ Failed to send to " + toEmail + ": " + response.getStatusCode());
            System.err.println("Response: " + response.getBody());
            throw new RuntimeException("Email API returned: " + response.getStatusCode());
        }
    }

    private String createEmailPayload(String toEmail, String subject, String htmlContent) {
        // Create a properly formatted JSON payload that Elastic Email expects
        return String.format(
                "{" +
                        "  \"Recipients\": {" +
                        "    \"To\": [\"%s\"]" +
                        "  }," +
                        "  \"Content\": {" +
                        "    \"Body\": [{" +
                        "      \"ContentType\": \"HTML\"," +
                        "      \"Charset\": \"UTF-8\"," +
                        "      \"Content\": %s" +
                        "    }]," +
                        "    \"From\": \"%s\"," +
                        "    \"FromName\": \"%s\"," +
                        "    \"Subject\": \"%s\"," +
                        "    \"ReplyTo\": \"%s\"," +
                        "    \"ReplyToName\": \"%s\"" +
                        "  }," +
                        "  \"Options\": {" +
                        "    \"TransactionType\": \"Unknown\"" +
                        "  }" +
                        "}",
                toEmail,
                escapeJsonString(htmlContent),
                "contact@x-workz.in",           // From email
                "Xworkz Team",                  // From name - FORCE THIS
                subject != null ? subject : "Update from Xworkz",
                "contact@x-workz.in",           // ReplyTo email
                "Xworkz Team"                   // ReplyTo name - FORCE THIS
        );
    }

    private String escapeJsonString(String input) {
        if (input == null) {
            return null;
        }
        return "\"" + input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t") + "\"";
    }

    // Test method with forced sender name
    public String testSenderIdentity() {
        try {
            Context context = new Context();
            context.setVariable("emailBody", "<h1>Sender Identity Test</h1><p>This email MUST show 'Xworkz Team' as sender.</p>");
            context.setVariable("imageName", "Test Image");
            context.setVariable("links", "");
            context.setVariable("imageUrl", "https://raw.githubusercontent.com/x-workzdev/weeklyTemplates/main/week1.jpg");

            String htmlContent = templateEngine.process("email-template", context);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-ElasticEmail-ApiKey", elasticEmailProperties.getApikey());

            String requestBody = String.format(
                    "{" +
                            "  \"Recipients\": {" +
                            "    \"To\": [\"%s\"]" +
                            "  }," +
                            "  \"Content\": {" +
                            "    \"Body\": [{" +
                            "      \"ContentType\": \"HTML\"," +
                            "      \"Charset\": \"UTF-8\"," +
                            "      \"Content\": %s" +
                            "    }]," +
                            "    \"From\": \"%s\"," +
                            "    \"FromName\": \"%s\"," +
                            "    \"Subject\": \"%s\"," +
                            "    \"ReplyTo\": \"%s\"," +
                            "    \"ReplyToName\": \"%s\"" +
                            "  }" +
                            "}",
                    elasticEmailProperties.getSender().getEmail(),
                    escapeJsonString(htmlContent),
                    "contact@x-workz.in",     // Hardcoded
                    "Xworkz Team",            // Hardcoded - FORCE THE NAME
                    "TEST: Sender Identity - Xworkz Team",
                    "contact@x-workz.in",     // Hardcoded
                    "Xworkz Team"             // Hardcoded
            );

            HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

            String apiUrl = elasticEmailProperties.getBaseurl() + SEND_EMAIL_ENDPOINT;
            ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode() == HttpStatus.OK || response.getStatusCode() == HttpStatus.ACCEPTED) {
                return "✅ Test email sent with FORCED sender name!\n" +
                        "Please check if sender shows as 'Xworkz Team' (not 'contact')";
            } else {
                return "❌ Test failed: " + response.getStatusCode() + " - " + response.getBody();
            }

        } catch (Exception e) {
            return "❌ Test error: " + e.getMessage();
        }
    }

    public String checkCurrentSender() {
        return "Current Sender Configuration:\n" +
                "Email: " + elasticEmailProperties.getSender().getEmail() + "\n" +
                "Name: " + elasticEmailProperties.getSender().getName() + "\n" +
                "API Key: " + (elasticEmailProperties.getApikey() != null ? "✅ Set" : "❌ Missing");
    }

    @Async
    public CompletableFuture<EmailSendResult> sendBulkEmailsAsync(List<String> emails, String subject,
                                                                  String body, String imageUrl, String links) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return sendBulkEmailWithTracking(emails, subject, body, imageUrl, links);
            } catch (Exception e) {
                EmailSendResult result = new EmailSendResult();
                result.setTotal(emails.size());
                result.incrementFailureCount();
                return result;
            }
        });
    }

    private static class EmailSendResult {
        private int total;
        private int successCount;
        private int failureCount;

        public int getTotal() { return total; }
        public void setTotal(int total) { this.total = total; }

        public int getSuccessCount() { return successCount; }
        public void incrementSuccessCount() { this.successCount++; }

        public int getFailureCount() { return failureCount; }
        public void incrementFailureCount() { this.failureCount++; }
    }
}