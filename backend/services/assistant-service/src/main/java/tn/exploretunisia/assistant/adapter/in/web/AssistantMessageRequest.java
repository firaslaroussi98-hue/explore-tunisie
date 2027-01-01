package tn.exploretunisia.assistant.adapter.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantMessageRequest(@NotBlank @Size(max = 300) String message) {

    /** Never the words of a visitor in a log. */
    @Override
    public String toString() {
        return "AssistantMessageRequest[...]";
    }
}
