package tn.exploretunisia.catalog;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.catalog.activity.ActivitySamples;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.application.ActivityModeration;
import tn.exploretunisia.catalog.activity.domain.ActivityContent;
import tn.exploretunisia.testsupport.TestInfrastructure;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Administrators manage the categories and the destinations; travelers and providers see the result at once. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class ManagedPlacesIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private MockMvc http;
    @Autowired
    private JsonMapper json;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private ActivityEditor editor;
    @Autowired
    private ActivityModeration moderation;

    private final RequestPostProcessor admin = as("ADMIN");
    /** Only letters, so that the search finds it as one word. */
    private final String unique = UUID.randomUUID().toString().replaceAll("[^a-f]", "") + "zq";

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onlyAdministratorsManageThem() throws Exception {
        for (String path : List.of("/api/v1/admin/categories", "/api/v1/admin/destinations")) {
            http.perform(get(path)).andExpect(status().isUnauthorized());
            for (String role : List.of("MODERATOR", "SUPPORT", "FINANCE", "PROVIDER", "TRAVELER")) {
                http.perform(get(path).with(as(role))).andExpect(status().isForbidden());
                send(post(path), Map.of(), as(role)).andExpect(status().isForbidden());
                send(put(path + "/" + UUID.randomUUID()), Map.of(), as(role)).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void aCategoryIsAddedRenamedAndHidden() throws Exception {
        String path = "/api/v1/admin/categories";
        String created = send(post(path), Map.of("code", "c-" + unique, "content", category("Old " + unique, true)), admin)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.publishedActivities").value(0))
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(json.readTree(created).path("id").asString());
        send(post(path), Map.of("code", "c-" + unique, "content", category("Other", true)), admin)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ADDRESS_TAKEN"));
        http.perform(get("/api/v1/categories")).andExpect(jsonPath("$[?(@.id == '" + id + "')].nameFr").value("Old " + unique));

        UUID activity = published(id, UUID.fromString("22222222-0000-0000-0000-000000000001"));
        assertThat(search("Old " + unique)).contains(activity.toString());

        send(put(path + "/" + id), Map.of("version", 0, "content", category("Renamed" + unique, true)), admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.publishedActivities").value(1));
        assertThat(search("Renamed" + unique)).contains(activity.toString());
        assertThat(searchText(activity)).contains("Description", "El Haouaria").doesNotContain("Old " + unique);
        send(put(path + "/" + id), Map.of("version", 0, "content", category("From an old page", true)), admin)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));

        send(put(path + "/" + id), Map.of("version", 1, "content", category("Renamed" + unique, false)), admin).andExpect(status().isOk());
        http.perform(get("/api/v1/categories")).andExpect(jsonPath("$[?(@.id == '" + id + "')]").isEmpty());
        http.perform(get(path).with(admin)).andExpect(jsonPath("$[?(@.id == '" + id + "')].active").value(false));
        http.perform(get("/api/v1/activities/" + activity)).andExpect(status().isOk());
        aPublicActivityKeepsTheHiddenOneButNoOtherCanTakeIt(activity, id);
        assertThat(jdbc.sql("SELECT action || ' ' || detail FROM audit_log WHERE target_id = ? ORDER BY occurred_at")
                .param(id.toString()).query(String.class).list()).containsExactly("CATEGORY_CREATED c-" + unique,
                "CATEGORY_CHANGED c-" + unique, "CATEGORY_CHANGED c-" + unique + ", hidden");
    }

    @Test
    void aDestinationIsAddedRenamedAndHidden() throws Exception {
        String path = "/api/v1/admin/destinations";
        String slug = "d-" + unique;
        String created = send(post(path), Map.of("slug", slug, "content", destination("Place" + unique, true)), admin)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(json.readTree(created).path("id").asString());
        http.perform(get("/api/v1/destinations/" + slug)).andExpect(status().isOk())
                .andExpect(jsonPath("$.countryCode").value("TN")).andExpect(jsonPath("$.latitude").value(37.2));

        UUID activity = published(UUID.fromString("11111111-0000-0000-0000-000000000001"), id);
        send(put(path + "/" + id), Map.of("version", 0, "content", destination("Harbour" + unique, true)), admin).andExpect(status().isOk());
        assertThat(search("Harbour" + unique)).contains(activity.toString());
        assertThat(searchText(activity)).contains("Description", "Boat trips").doesNotContain("Place" + unique);

        send(put(path + "/" + id), Map.of("version", 1, "content", destination("Harbour" + unique, false)), admin).andExpect(status().isOk());
        http.perform(get("/api/v1/destinations/" + slug)).andExpect(status().isNotFound());
        send(put(path + "/" + UUID.randomUUID()), Map.of("version", 0, "content", destination("X", true)), admin)
                .andExpect(status().isNotFound());
    }

    @Test
    void anIncompleteOneIsRefused() throws Exception {
        String path = "/api/v1/admin/categories";
        for (String code : List.of("With Space", "UPPER", "a--b", "-a", "a/b", "")) {
            send(post(path), Map.of("code", code, "content", category("Name", true)), admin).andExpect(status().isBadRequest());
        }
        for (String name : List.of(" ", "two\nlines", "x".repeat(101))) {
            Map<String, Object> content = category("Name", true);
            content.put("nameAr", name);
            send(post(path), Map.of("code", "x-" + unique, "content", content), admin).andExpect(status().isBadRequest());
        }
        Map<String, Object> half = destination("Name", true);
        half.remove("longitude");
        send(post("/api/v1/admin/destinations"), Map.of("slug", "x-" + unique, "content", half), admin).andExpect(status().isBadRequest());
    }

    private static Map<String, Object> category(String name, boolean active) {
        return new HashMap<>(Map.of("nameFr", name, "nameAr", "اسم", "nameEn", name, "sortOrder", 900, "active", active));
    }

    private static Map<String, Object> destination(String name, boolean active) {
        Map<String, Object> content = category(name, active);
        content.putAll(Map.of("summaryFr", "Un port", "summaryAr", "ميناء", "summaryEn", "A port", "region", "Bizerte",
                "latitude", 37.2, "longitude", 9.8));
        return content;
    }

    private void aPublicActivityKeepsTheHiddenOneButNoOtherCanTakeIt(UUID activity, UUID category) {
        UUID provider = jdbc.sql("SELECT provider_id FROM activity WHERE id = ?").param(activity).query(UUID.class).single();
        ActivitySamples.signIn(UUID.randomUUID(), provider);
        var work = editor.get(activity);
        var saved = editor.save(activity, work.version(), work.live());
        editor.submit(activity, saved.version());
        var draft = editor.create(ActivitySamples.emptyDraft());
        ActivityContent sample = ActivitySamples.emptyDraft();
        assertThatThrownBy(() -> editor.save(draft.id(), draft.version(), new ActivityContent(category, sample.destinationId(),
                null, null, null, null, null, null, null, sample.languages(), sample.tags(), sample.originalLanguage(), sample.texts(),
                sample.photos()))).hasMessageContaining("category");
        SecurityContextHolder.clearContext();
    }

    private UUID published(UUID category, UUID destination) {
        ActivitySamples.signIn(UUID.randomUUID(), UUID.randomUUID());
        var draft = editor.create(ActivitySamples.emptyDraft());
        ActivityContent sample = ActivitySamples.content("Outing", ActivitySamples.photo(jdbc, draft.id()));
        var ready = editor.save(draft.id(), draft.version(), new ActivityContent(category, destination, sample.durationMinutes(),
                sample.minParticipants(), sample.maxParticipants(), sample.priceAmount(), null, null, sample.cancellationPolicy(),
                sample.languages(), sample.tags(), sample.originalLanguage(), sample.texts(), sample.photos()));
        var sent = editor.submit(draft.id(), ready.version());
        ActivitySamples.signIn(UUID.randomUUID(), null);
        moderation.approve(draft.id(), sent.version());
        SecurityContextHolder.clearContext();
        return draft.id();
    }

    private String search(String words) throws Exception {
        return http.perform(get("/api/v1/activities").param("q", words)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String searchText(UUID activity) {
        return jdbc.sql("SELECT search_text FROM activity WHERE id = ?").param(activity).query(String.class).single();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Object body, RequestPostProcessor who) throws Exception {
        return http.perform(request.with(who).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private static RequestPostProcessor as(String role) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
