package tn.exploretunisia.assistant.application;

import tn.exploretunisia.assistant.domain.Place;

import java.util.List;

public interface Places {

    /** The regions and destinations of the site; empty when they cannot be read. */
    List<Place> all();
}
