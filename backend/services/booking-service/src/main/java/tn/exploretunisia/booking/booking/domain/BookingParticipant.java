package tn.exploretunisia.booking.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "booking_participant")
public class BookingParticipant {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_id", nullable = false, updatable = false)
    private UUID bookingId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "age_group", nullable = false, length = 16)
    private ParticipantAgeGroup ageGroup;

    protected BookingParticipant() {
        // for JPA
    }

    public static BookingParticipant of(UUID bookingId, String fullName, ParticipantAgeGroup ageGroup) {
        BookingParticipant p = new BookingParticipant();
        p.id = UUID.randomUUID();
        p.bookingId = bookingId;
        p.fullName = fullName;
        p.ageGroup = ageGroup == null ? ParticipantAgeGroup.ADULT : ageGroup;
        return p;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public String getFullName() {
        return fullName;
    }

    public ParticipantAgeGroup getAgeGroup() {
        return ageGroup;
    }
}
