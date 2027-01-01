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
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Collectors;

/** Asks the server of llama.cpp. The grammar leaves the model no room for words of its own. */
@Component
class LlamaModel implements LanguageModel {

    private static final Logger log = LoggerFactory.getLogger(LlamaModel.class);
    /** A whole search is about 35. */
    private static final int MOST_TOKENS = 80;

    private final RestClient http;
    private final JsonMapper json;
    private final String instructions = resource("assistant/instructions.txt");
    private final String grammar = resource("assistant/grammar.gbnf");
    private final AtomicBoolean warming = new AtomicBoolean();
    private final boolean enabled;

    LlamaModel(AssistantProperties properties, JsonMapper json) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(1_000);
        requests.setReadTimeout(properties.modelTimeout());
        this.http = RestClient.builder().baseUrl(properties.modelUrl()).requestFactory(requests).build();
        this.json = json;
        this.enabled = properties.enabled();
    }

    @Override
    public Sorted sort(String message) {
        try {
            return ask(message);
        } catch (AssistantUnavailableException ex) {
            warmUp();
            throw ex;
        }
    }

    private Sorted ask(String message) {
        try {
            byte[] body = http.post().uri("/v1/chat/completions").contentType(MediaType.APPLICATION_JSON).body(json.writeValueAsBytes(Map.of(
                    "messages", List.of(Map.of("role", "system", "content", instructions), Map.of("role", "user", "content", message)),
                    "temperature", 0, "max_tokens", MOST_TOKENS, "cache_prompt", true,
                    "chat_template_kwargs", Map.of("enable_thinking", false),
                    "grammar", grammar)))
                    .retrieve().body(byte[].class);
            return read(json.readTree(body).path("choices").path(0).path("message").path("content").asString(""));
        } catch (RestClientException | JacksonException | IllegalArgumentException ex) {
            // Only its class: the message of the error could repeat what the visitor wrote.
            log.warn("The AI model gave no answer: {}", ex.getClass().getSimpleName());
            throw new AssistantUnavailableException("ASSISTANT_UNAVAILABLE", "The AI model gave no answer");
        }
    }

    /** One line, like "pay_how" or "search;theme=boat;place=none;people=2;price=0;when=friday": half as long as JSON, so twice as fast. */
    static Sorted read(String line) {
        String[] parts = line.strip().split(";");
        Map<String, String> said = Arrays.stream(parts).skip(1).map(part -> part.split("=", 2)).filter(part -> part.length == 2)
                .collect(Collectors.toMap(part -> part[0], part -> part[1], (first, second) -> first));
        if (parts[0].isBlank() || parts.length > 1 && said.size() != 5) {
            throw new IllegalArgumentException("not in our form");
        }
        return new Sorted(parts[0], said.getOrDefault("theme", "none"), said.getOrDefault("place", "none"), Integer.parseInt(said.getOrDefault("people", "0")),
                Integer.parseInt(said.getOrDefault("price", "0")), said.getOrDefault("when", "none"));
    }

    /**
     * After a start the model first has to read our instructions, which takes longer than a visitor waits; what it has read stays when a try is given up.
     * It may also start long after this service, or again later.
     */
    @EventListener(ApplicationReadyEvent.class)
    void warmUp() {
        if (!enabled || !warming.compareAndSet(false, true)) {
            return;
        }
        Thread.ofVirtual().name("assistant-warm-up").start(() -> {
            while (true) {
                try {
                    ask("hello");
                    warming.set(false);
                    log.info("The AI model is ready");
                    return;
                } catch (AssistantUnavailableException ex) {
                    LockSupport.parkNanos(Duration.ofSeconds(10).toNanos());
                }
            }
        });
    }

    private static String resource(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).strip();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
