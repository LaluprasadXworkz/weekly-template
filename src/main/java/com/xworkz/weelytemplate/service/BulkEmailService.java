package com.xworkz.weelytemplate.service;

import com.xworkz.weelytemplate.configuration.ElasticEmailProperties;
import com.xworkz.weelytemplate.repo.EmailRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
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

        System.out.println("✅ Using provided image URL: " + imageUrl);

        return templateEngine.process("email-template", context);
    }

    private void sendSingleEmail(String toEmail, String subject, String htmlContent) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-ElasticEmail-ApiKey", elasticEmailProperties.getApikey());

        Map<String, Object> requestBody = new HashMap<>();

        // Recipients
        Map<String, Object> recipients = new HashMap<>();
        recipients.put("To", new String[]{toEmail});
        requestBody.put("Recipients", recipients);

        // Content
        Map<String, Object> content = new HashMap<>();
        content.put("From", elasticEmailProperties.getSender().getEmail());
        content.put("FromName", elasticEmailProperties.getSender().getName());
        content.put("Subject", subject != null ? subject : "Weekly Update from X-workz");

        // Body
        Map<String, Object> emailBody = new HashMap<>();
        emailBody.put("ContentType", "HTML");
        emailBody.put("Content", htmlContent);
        content.put("Body", new Object[]{emailBody});

        requestBody.put("Content", content);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        String apiUrl = elasticEmailProperties.getBaseurl() + SEND_EMAIL_ENDPOINT;
        ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.POST, entity, String.class);

        if (response.getStatusCode() != HttpStatus.OK && response.getStatusCode() != HttpStatus.ACCEPTED) {
            throw new RuntimeException("Email API returned: " + response.getStatusCode() + " - " + response.getBody());
        }

        System.out.println("✅ Email sent to: " + toEmail);
    }

    // Test method to verify everything works
    public String testElasticEmailConnection() {
        try {
            Context context = new Context();
            context.setVariable("emailBody", "<h1>Connection Test</h1><p>Testing Elastic Email API connection.</p>");
            context.setVariable("imageName", "Test Image");
            context.setVariable("links", "");
            context.setVariable("imageUrl", "https://raw.githubusercontent.com/x-workzdev/weeklyTemplates/main/week1.jpg");

            String htmlContent = templateEngine.process("email-template", context);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-ElasticEmail-ApiKey", elasticEmailProperties.getApikey());

            Map<String, Object> requestBody = new HashMap<>();

            Map<String, Object> recipients = new HashMap<>();
            recipients.put("To", new String[]{elasticEmailProperties.getSender().getEmail()});
            requestBody.put("Recipients", recipients);

            Map<String, Object> content = new HashMap<>();
            content.put("From", elasticEmailProperties.getSender().getEmail());
            content.put("FromName", elasticEmailProperties.getSender().getName());
            content.put("Subject", "Elastic Email Connection Test");

            Map<String, Object> emailBody = new HashMap<>();
            emailBody.put("ContentType", "HTML");
            emailBody.put("Content", htmlContent);
            content.put("Body", new Object[]{emailBody});

            requestBody.put("Content", content);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            String apiUrl = elasticEmailProperties.getBaseurl() + SEND_EMAIL_ENDPOINT;
            ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode() == HttpStatus.OK || response.getStatusCode() == HttpStatus.ACCEPTED) {
                return "✅ Elastic Email connection test passed! Test email sent.";
            } else {
                return "❌ Elastic Email connection failed: " + response.getStatusCode() + " - " + response.getBody();
            }

        } catch (Exception e) {
            return "❌ Elastic Email connection test failed: " + e.getMessage();
        }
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