package tn.exploretunisia.assistant.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.assistant.application.Assistant;

@RestController
@RequestMapping("/api/v1/assistant/messages")
@Tag(name = "Assistant", description = "Sorts a message with our own AI model. Nothing of it is kept.")
public class AssistantController {

    private final Assistant assistant;

    AssistantController(Assistant assistant) {
        this.assistant = assistant;
    }

    @PostMapping
    @Operation(summary = "A search with filters, the name of one of our answers, or UNKNOWN")
    public AssistantReplyResponse send(@Valid @RequestBody AssistantMessageRequest request) {
        return AssistantReplyResponse.of(assistant.reply(request.message()));
    }
}
