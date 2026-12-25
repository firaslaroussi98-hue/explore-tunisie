package tn.exploretunisia.catalog.activity.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.shared.config.SecurityConfig;
import tn.exploretunisia.catalog.shared.error.ResourceNotFoundException;

import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ActivityPublicController.class,
        properties = {"etx.security.enabled=false", "etx.outbox.publisher.enabled=false"})
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class ActivityPublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ActivityService activityService;

    private ActivityDetailResponse detail(UUID id, String title) {
        return new ActivityDetailResponse(id, UUID.randomUUID(), "slug", title, null, null, ActivityStatus.PUBLISHED,
                UUID.randomUUID(), UUID.randomUUID(), 60, 1, 10, null, "TND", null, null, null, null, null,
                null, null, null, null, null, null, null);
    }

    @Test
    void returnsPublishedActivity() throws Exception {
        UUID id = UUID.randomUUID();
        when(activityService.getPublic(id)).thenReturn(detail(id, "Boat trip"));

        mockMvc.perform(get("/api/v1/activities/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.title").value("Boat trip"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void returns404WhenActivityMissingOrNotPublic() throws Exception {
        UUID id = UUID.randomUUID();
        when(activityService.getPublic(id)).thenThrow(new ResourceNotFoundException("Activity", id));

        mockMvc.perform(get("/api/v1/activities/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("Activity_NOT_FOUND"));
    }
}
