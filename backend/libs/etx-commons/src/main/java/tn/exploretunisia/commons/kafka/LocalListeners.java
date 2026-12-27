package tn.exploretunisia.commons.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.AcknowledgingConsumerAwareMessageListener;
import org.springframework.kafka.listener.MessageListenerContainer;

import java.util.Arrays;
import java.util.List;

/** Calls the {@code @KafkaListener} methods of this program without Kafka, so no other service sees the event again. */
class LocalListeners implements FailedEvents.Listeners {

    private final KafkaListenerEndpointRegistry registry;

    LocalListeners(KafkaListenerEndpointRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void handle(String topic, String key, String payload) {
        List<MessageListenerContainer> found = registry.getListenerContainers().stream()
                .filter(container -> container.getContainerProperties().getTopics() != null
                        && Arrays.asList(container.getContainerProperties().getTopics()).contains(topic)).toList();
        if (found.isEmpty()) {
            throw new IllegalStateException("Nothing listens to " + topic + " any more");
        }
        for (MessageListenerContainer container : found) {
            listener(container).onMessage(new ConsumerRecord<>(topic, 0, 0, key, payload), null, null);
        }
    }

    @SuppressWarnings("unchecked")
    private static AcknowledgingConsumerAwareMessageListener<Object, Object> listener(MessageListenerContainer container) {
        return (AcknowledgingConsumerAwareMessageListener<Object, Object>) container.getContainerProperties().getMessageListener();
    }
}
