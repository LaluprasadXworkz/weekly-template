package com.xworkz.weelytemplate.repo;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

@Repository
public class EmailRepository {

    private static final String EMAIL_CSV_FILE = "emails.csv";
//    private static final String EMAIL_CSV_FILE = "emailsTests.csv";

    private List<String> cachedEmails = null;

    public List<String> findAllActiveEmails() {
        if (cachedEmails != null) {
            System.out.println("📁 Returning cached emails: " + cachedEmails.size());
            return new ArrayList<>(cachedEmails);
        }

        List<String> emails = readEmailsFromCSV();
        cachedEmails = new ArrayList<>(emails);
        return emails;
    }

    private List<String> readEmailsFromCSV() {
        List<String> emails = new ArrayList<>();

        try {
            System.out.println("🔍 Looking for CSV file: " + EMAIL_CSV_FILE);

            ClassPathResource resource = new ClassPathResource(EMAIL_CSV_FILE);

//            if (!resource.exists()) {
//                System.err.println("❌ CSV file not found: " + EMAIL_CSV_FILE);
//                System.out.println("📋 Using default email list instead");
//                return getDefaultEmails();
//            }

            System.out.println("✅ CSV file found, reading emails...");

            BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream()));
            String line;
            boolean isFirstLine = true;
            int lineCount = 0;

            while ((line = reader.readLine()) != null) {
                lineCount++;
                String email = line.trim();

                // Skip header row and empty lines
                if (isFirstLine) {
                    System.out.println("📖 Header detected: " + line);
                    isFirstLine = false;
                    continue;
                }

                if (!email.isEmpty() && !email.equals("email") && email.contains("@")) {
                    emails.add(email);
                }
            }

            reader.close();
            System.out.println("✅ Successfully loaded " + emails.size() + " emails from " + lineCount + " lines in CSV file");

        } catch (Exception e) {
            System.err.println("❌ Error reading emails from CSV: " + e.getMessage());
            e.printStackTrace();
//            return getDefaultEmails();
        }

        return emails;
    }

    private List<String> getDefaultEmails() {
        System.out.println("⚠️ Using default fallback email list");
        return List.of(
                "testuser1@gmail.com",
                "demo.user2@yahoo.com",
                "sampleuser3@hotmail.com",
                "xworkzdev4@gmail.com",
                "laluprasadm.xworkz@gmail.com",
                "laluprasad245527@gmail.com"
        );
    }

    public int getTotalEmailCount() {
        return findAllActiveEmails().size();
    }

    public List<String> getEmailsWithLimit(int limit) {
        List<String> allEmails = findAllActiveEmails();
        if (limit >= allEmails.size()) {
            return allEmails;
        }
        return allEmails.subList(0, limit);
    }

    public void clearCache() {
        cachedEmails = null;
        System.out.println("🧹 Email cache cleared");
    }

    // Debug method to check CSV file details
    public String getCsvFileInfo() {
        try {
            ClassPathResource resource = new ClassPathResource(EMAIL_CSV_FILE);
            if (resource.exists()) {
                return "✅ CSV file exists: " + EMAIL_CSV_FILE;
            } else {
                return "❌ CSV file not found: " + EMAIL_CSV_FILE;
            }
        } catch (Exception e) {
            return "❌ Error checking CSV file: " + e.getMessage();
        }
    }
}