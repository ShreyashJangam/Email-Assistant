// ===============================
// EmailGeneratorService.java
// ===============================
package com.email.writer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class EmailGeneratorService {

    private final WebClient webClient;
    private final String apiKey;

    public EmailGeneratorService(
            WebClient.Builder webClientBuilder,
            @Value("${gemini.api.url}") String baseUrl,
            @Value("${gemini.api.key}") String geminiApiKey) {

        this.apiKey = geminiApiKey;
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
    }

    public String generateEmailReply(EmailRequest emailRequest) {
        System.out.println("Email Content: " + emailRequest.getEmailContent());
        System.out.println("Tone: " + emailRequest.getTone());
        try {
            String prompt = buildPrompt(emailRequest);

            String requestBody = """
        {
          "contents":[
            {
              "parts":[
                {"text":"%s"}
              ]
            }
          ]
        }
        """.formatted(prompt);

            String response = webClient.post()
                    .uri("/v1beta/models/gemini-2.0-flash:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            return extractResponseContent(response);

        } catch (Exception e) {
            if(e.getMessage().contains("429")) {
                return "Gemini API quota exceeded. Try again later.";
            }
            return "Error generating email.";
        }
    }

    private String extractResponseContent(String response) {

        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(response);

            return root.path("candidates")
                    .get(0)
                    .path("content")
                    .path("parts")
                    .get(0)
                    .path("text")
                    .asText();

        } catch (Exception e) {
            if(e.getMessage().contains("429")) {
                return "Gemini API limit exceeded. Please try later.";
            }
            return "Something went wrong.";
        }
    }

    private String buildPrompt(EmailRequest emailRequest) {

        StringBuilder prompt = new StringBuilder();

        prompt.append("Generate a professional email reply.");

        if (emailRequest.getTone() != null &&
            !emailRequest.getTone().isEmpty()) {

            prompt.append(" Use a ")
                    .append(emailRequest.getTone())
                    .append(" tone.");
        }

        prompt.append("\nOriginal Email:\n")
                .append(emailRequest.getEmailContent());

        return prompt.toString();
    }
}