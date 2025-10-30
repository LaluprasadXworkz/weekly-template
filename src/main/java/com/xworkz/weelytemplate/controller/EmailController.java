package com.xworkz.weelytemplate.controller;

import com.xworkz.weelytemplate.service.BulkEmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/email")
@CrossOrigin(origins = "*")
public class EmailController {

    @Autowired
    private BulkEmailService bulkEmailService;

    @PostMapping(value = "/sentBulkEmailToOldDatabase/{subject}", consumes = "multipart/form-data")
    public String sentBulkEmailToOldDatabase(@RequestPart(required = true, value = "imageUrl") String imageUrl,
                                             @PathVariable(required = false, value = "") String subject,
                                             @RequestParam(required = false, value = "") String emailBody,
                                             @RequestParam(required = false, value = "") String links) {
        System.out.println("EmailController - Bulk Email Endpoint Hit");
        System.out.println("📸 Image URL: " + imageUrl);
        System.out.println("📧 Subject: " + subject);
        return bulkEmailService.sentBulkEmailToOldDatabase(subject, emailBody, imageUrl, links);
    }

    @GetMapping("/test")
    public ResponseEntity<String> testApi() {
        System.out.println("✅ Test endpoint called - API is working!");
        return ResponseEntity.ok("🎉 Email Service API is working perfectly!");
    }

    @GetMapping("/test-connection")
    public ResponseEntity<String> testElasticEmailConnection() {
        System.out.println("🔗 Testing Elastic Email connection...");
        String result = bulkEmailService.testElasticEmailConnection();
        return ResponseEntity.ok(result);
    }
}