package com.xworkz.weelytemplate.controller;

import com.xworkz.weelytemplate.service.BulkEmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
        System.out.println("📧 Sending bulk emails with FORCED sender name: Xworkz Team");
        return bulkEmailService.sentBulkEmailToOldDatabase(subject, emailBody, imageUrl, links);
    }

//    @GetMapping("/test-sender")
//    public ResponseEntity<String> testSenderIdentity() {
//        System.out.println("👤 Testing FORCED sender name...");
//        String result = bulkEmailService.testSenderIdentity();
//        return ResponseEntity.ok(result);
//    }
//
//    @GetMapping("/check-sender")
//    public ResponseEntity<String> checkCurrentSender() {
//        String config = bulkEmailService.checkCurrentSender();
//        return ResponseEntity.ok(config);
//    }

    @GetMapping("/test")
    public ResponseEntity<String> testApi() {
        return ResponseEntity.ok("✅ Email Service API is working!");
    }
}