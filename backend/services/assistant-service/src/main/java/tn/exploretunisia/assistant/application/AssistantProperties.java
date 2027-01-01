package tn.exploretunisia.assistant.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param atOnce  messages that the model works on at the same time
 * @param waiting how many more may wait
 * @param maxWait how long they wait; with the time of the model it stays below the limit of the gateway
 */
@ConfigurationProperties("etx.assistant")
public record AssistantProperties(boolean enabled, String modelUrl, String catalogUrl, int atOnce, int waiting, Duration maxWait, Duration modelTimeout) {
}
