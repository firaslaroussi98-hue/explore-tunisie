package tn.exploretunisia.catalog.activity.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.ActivityDetailResponse;
import tn.exploretunisia.catalog.activity.application.ActivityService;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.TextLanguage;
import tn.exploretunisia.catalog.shared.config.SecurityConfig;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ActivityPublicController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class ActivityPublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ActivityService activityService;

    private ActivityDetailResponse detail(UUID id, String title) {
        return new ActivityDetailResponse(id, UUID.randomUUID(), "Provider", "slug", title, ActivityStatus.PUBLISHED,
                TextLanguage.FR, Map.of(), UUID.randomUUID(), UUID.randomUUID(), 60, 1, 10, 1000, "TND", null, null,
                null, Set.of(), Set.of(), null, List.of(), null, null, null, List.of());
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
                .andExpect(jsonPath("$.code").value("ACTIVITY_NOT_FOUND"));
    }
}
