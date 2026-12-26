package tn.exploretunisia.review.review.adapter.in.web;

import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import tn.exploretunisia.review.review.adapter.in.web.dto.CreateReviewRequest;
import tn.exploretunisia.review.review.adapter.in.web.dto.PublicReviewResponse;
import tn.exploretunisia.review.review.adapter.in.web.dto.MyReviewResponse;
import tn.exploretunisia.review.review.application.ReviewService;
import tn.exploretunisia.review.review.domain.CompletedBooking;
import tn.exploretunisia.review.review.domain.Review;
import tn.exploretunisia.review.review.domain.ReviewModerationStatus;
import tn.exploretunisia.review.shared.config.SecurityConfig;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReviewController.class)
@Import(SecurityConfig.class)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper objectMapper;

    @MockitoBean
    private ReviewService reviewService;

    @MockitoBean
    private CurrentPrincipal currentPrincipal;

    @Test
    @WithMockUser(username = "123e4567-e89b-12d3-a456-426614174000", authorities = {"TRAVELER"})
    void shouldCreateReview() throws Exception {
        var bookingId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
        var request = new CreateReviewRequest(bookingId, 5, "Excellent experience!");

        var review = Review.create(
            booking(),
            5,
            "Excellent experience!",
            2000,
            Instant.now()
        );
        // Manually set the ID for testing
        try {
            var field = Review.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(review, UUID.fromString("123e4567-e89b-12d3-a456-426614174002"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        when(reviewService.createReview(eq(bookingId), eq(5), eq("Excellent experience!")))
            .thenReturn(MyReviewResponse.from(review));

        mockMvc.perform(post("/api/v1/reviews")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.rating").value(5))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.moderationNotes").doesNotExist())
            .andExpect(jsonPath("$.moderatedBy").doesNotExist());

        verify(reviewService).createReview(eq(bookingId), eq(5), eq("Excellent experience!"));
    }

    @Test
    @WithMockUser(username = "123e4567-e89b-12d3-a456-426614174000", authorities = {"TRAVELER"})
    void shouldGetApprovedReviewsByActivity() throws Exception {
        var activityId = UUID.fromString("123e4567-e89b-12d3-a456-426614174003");
        var review = Review.create(
            booking(),
            5,
            "Great",
            2000,
            Instant.now()
        );
        // Manually set the ID
        try {
            var field = Review.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(review, UUID.fromString("123e4567-e89b-12d3-a456-426614174004"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        // Approve it
        review.moderate(ReviewModerationStatus.APPROVED, UUID.randomUUID(), "Approved", Instant.now());

        when(reviewService.getReviewsForActivity(eq(activityId), any()))
            .thenReturn(PageResponse.of(List.of(PublicReviewResponse.from(review)), 0, 20, 1));

        mockMvc.perform(get("/api/v1/activities/" + activityId + "/reviews"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].rating").value(5))
            .andExpect(jsonPath("$.items[0].userId").doesNotExist())
            .andExpect(jsonPath("$.items[0].moderatedBy").doesNotExist())
            .andExpect(jsonPath("$.items[0].moderationNotes").doesNotExist());
    }

    @Test
    @WithMockUser(username = "123e4567-e89b-12d3-a456-426614174000", authorities = {"TRAVELER"})
    void shouldValidateRating() throws Exception {
        var request = new CreateReviewRequest(UUID.randomUUID(), 6, "Content");

        mockMvc.perform(post("/api/v1/reviews")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());

        verify(reviewService, never()).createReview(any(), anyInt(), any());
    }

    @Test
    @WithMockUser(username = "123e4567-e89b-12d3-a456-426614174000", authorities = {"TRAVELER"})
    void shouldValidateCommentLength() throws Exception {
        var request = new CreateReviewRequest(UUID.randomUUID(), 5, "A".repeat(2001));

        mockMvc.perform(post("/api/v1/reviews")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRequireAuthenticationForCreatingReview() throws Exception {
        var request = new CreateReviewRequest(UUID.randomUUID(), 5, "Content");

        mockMvc.perform(post("/api/v1/reviews")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isUnauthorized());
    }

    private static CompletedBooking booking() {
        Instant now = Instant.now();
        return new CompletedBooking(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Kayak", now, now);
    }
}
