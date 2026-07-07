package com.smart.attendance.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")   // ← changed from "/ai" to "/api/ai"
public class AiProxyController {

    @Value("${groq.api.key}")
    private String groqApiKey;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostMapping("/chat")
    public ResponseEntity<String> chat(@RequestBody String body) {

        System.out.println("=== AI CHAT REQUEST RECEIVED ===");
        System.out.println("Request Body: " + body);

        if (groqApiKey == null || groqApiKey.trim().isEmpty()) {
            System.err.println("ERROR: groq.api.key is NOT configured in application.properties!");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("{\"error\": \"Groq API key is not configured on server\"}");
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(groqApiKey);

            HttpEntity<String> request = new HttpEntity<>(body, headers);

            ResponseEntity<String> groqResponse = restTemplate.exchange(
                    "https://api.groq.com/openai/v1/chat/completions",
                    HttpMethod.POST,
                    request,
                    String.class
            );

            System.out.println("Groq Response Status: " + groqResponse.getStatusCode());
            return ResponseEntity.status(groqResponse.getStatusCode())
                                 .body(groqResponse.getBody());

        } catch (HttpClientErrorException | HttpServerErrorException e) {
            System.err.println("Groq API Error [" + e.getStatusCode() + "]: " + e.getResponseBodyAsString());
            return ResponseEntity.status(e.getStatusCode())
                    .body(e.getResponseBodyAsString());
        } catch (Exception e) {
            System.err.println("Unexpected Error in /api/ai/chat: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("{\"error\": \"Internal server error: " + e.getMessage() + "\"}");
        }
    }

    @PostMapping("/insights")
    public ResponseEntity<Map<String, String>> insights(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String auth) {

        String prompt = (String) body.get("prompt");
        if (prompt == null || prompt.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "prompt is required"));
        }

        try {
            Map<String, Object> groqBody = Map.of(
                "model",      "llama-3.3-70b-versatile",
                "max_tokens", 1500,
                "messages",   List.of(Map.of("role", "user", "content", prompt))
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(groqApiKey);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(groqBody, headers);

            ResponseEntity<String> groqResponse = restTemplate.exchange(
                "https://api.groq.com/openai/v1/chat/completions",
                HttpMethod.POST,
                request,
                String.class
            );

            JsonNode root = objectMapper.readTree(groqResponse.getBody());
            String text = root.path("choices").get(0).path("message").path("content").asText();

            return ResponseEntity.ok(Map.of("text", text));

        } catch (Exception e) {
            System.err.println("Insights error: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }
}