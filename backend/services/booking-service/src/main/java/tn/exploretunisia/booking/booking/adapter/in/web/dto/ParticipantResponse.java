package tn.exploretunisia.booking.booking.adapter.in.web.dto;

import tn.exploretunisia.booking.booking.domain.BookingParticipant;
import tn.exploretunisia.booking.booking.domain.ParticipantAgeGroup;

public record ParticipantResponse(
        String fullName,
        ParticipantAgeGroup ageGroup
) {

    public static ParticipantResponse from(BookingParticipant p) {
        return new ParticipantResponse(p.getFullName(), p.getAgeGroup());
    }
}
