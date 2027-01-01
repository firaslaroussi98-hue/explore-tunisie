package tn.exploretunisia.assistant.application;

import tn.exploretunisia.assistant.domain.Answer;
import tn.exploretunisia.assistant.domain.Search;

/** One of both, or neither: then the assistant does not know. */
public record Reply(Answer answer, Search search) {
}
