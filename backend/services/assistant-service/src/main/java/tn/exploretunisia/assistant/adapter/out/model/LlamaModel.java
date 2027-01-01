package tn.exploretunisia.assistant.adapter.out.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.assistant.application.AssistantProperties;
import tn.exploretunisia.assistant.application.AssistantUnavailableException;
import tn.exploretunisia.assistant.application.LanguageModel;
import tn.exploretunisia.assistant.domain.Sorted;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

/** Asks the server of llama.cpp. The schema leaves the model no room for words of its own. */
@Component
class LlamaModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(LlamaModel.class);
    /** A whole search is about 60. */
    private static final int MOST_TOKENS = 120;

    private final RestClient http;
    private final JsonMapper json;
    private final String instructions = resource("assistant/instructions.txt");
    private final JsonNode schema;
    private final boolean enabled;

    LlamaModel(AssistantProperties properties, JsonMapper json) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(1_000);
        requests.setReadTimeout(properties.modelTimeout());
        this.http = RestClient.builder().baseUrl(properties.modelUrl()).requestFactory(requests).build();
        this.json = json;
        this.enabled = properties.enabled();
        this.schema = json.readTree(resource("assistant/schema.json"));
    }

    @Override
    public Sorted sort(String message) {
        try {
            byte[] body = http.post().uri("/v1/chat/completions").contentType(MediaType.APPLICATION_JSON).body(json.writeValueAsBytes(Map.of(
                    "messages", List.of(Map.of("role", "system", "content", instructions), Map.of("role", "user", "content", message)),
                    "temperature", 0, "max_tokens", MOST_TOKENS, "cache_prompt", true,
                    "chat_template_kwargs", Map.of("enable_thinking", false),
                    "response_format", Map.of("type", "json_schema", "json_schema", Map.of("name", "sorted", "strict", true, "schema", schema)))))
                    .retrieve().body(byte[].class);
            JsonNode chosen = json.readTree(json.readTree(body).path("choices").path(0).path("message").path("content").asString(""));
            return new Sorted(chosen.path("topic").asString("none"), chosen.path("theme").asString("none"), chosen.path("place").asString("none"),
                    chosen.path("people").asInt(0), chosen.path("maxPrice").asInt(0), chosen.path("when").asString("none"));
        } catch (RestClientException | JacksonException | IllegalArgumentException ex) {
            // Only its class: the message of the error could repeat what the visitor wrote.
            log.warn("The AI model gave no answer: {}", ex.getClass().getSimpleName());
            throw new AssistantUnavailableException("ASSISTANT_UNAVAILABLE", "The AI model gave no answer");
        }
    }

    /** The first message after a start reads our instructions, which takes longer than a visitor waits. */
    @EventListener(ApplicationReadyEvent.class)
    void warmUp() {
        if (enabled) {
            Thread.ofVirtual().name("assistant-warm-up").start(() -> {
                for (int attempt = 0; attempt < 20; attempt++) {
                    try {
                        sort("hello");
                        log.info("The AI model is ready");
                        return;
                    } catch (AssistantUnavailableException ex) {
                        LockSupport.parkNanos(Duration.ofSeconds(10).toNanos());
                    }
                }
            });
        }
    }

    private static String resource(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).strip();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
