package tn.exploretunisia.assistant.application;

import tn.exploretunisia.assistant.domain.Sorted;

/** Our own AI model. It gets one message and nothing about who wrote it. */
public interface LanguageModel {

    /** @throws AssistantUnavailableException when it does not answer in time */
    Sorted sort(String message);
}
