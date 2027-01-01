package tn.exploretunisia.assistant.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import tn.exploretunisia.assistant.application.Reply;
import tn.exploretunisia.assistant.domain.Answer;
import tn.exploretunisia.assistant.domain.Search;

import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AssistantReplyResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Kind kind,
        @Schema(description = "With ANSWER: which of our answers; the page has its words") Answer answer,
        @Schema(description = "With SEARCH") AssistantSearch search
) {
    public enum Kind { SEARCH, ANSWER, UNKNOWN }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AssistantSearch(
            @Schema(description = "Slug") String region,
            @Schema(description = "Slug") String destination,
            @Schema(description = "Code") String category,
            @Schema(description = "Search words") String words,
            Integer people,
            @Schema(description = "Millimes for each person") Long maxPrice,
            @Schema(description = "A day in Tunisia") LocalDate date) {

        private static AssistantSearch of(Search one) {
            return new AssistantSearch(one.region(), one.destination(), one.category(), one.words(), one.people(), one.maxPrice(), one.date());
        }
    }

    static AssistantReplyResponse of(Reply reply) {
        if (reply.search() != null) {
            return new AssistantReplyResponse(Kind.SEARCH, null, AssistantSearch.of(reply.search()));
        }
        return new AssistantReplyResponse(reply.answer() == null ? Kind.UNKNOWN : Kind.ANSWER, reply.answer(), null);
    }
}
