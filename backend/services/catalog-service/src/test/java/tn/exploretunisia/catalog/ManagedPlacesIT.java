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

import java.time.LocalDate;
import java.time.ZoneId;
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

    private static final String ARCHIVE = "/api/v1/admin/archive/";
    private static final String CAP_BON = "33333333-0000-0000-0000-000000000002";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Africa/Tunis"));

    private final RequestPostProcessor admin = as("ADMIN");
    private final RequestPostProcessor superAdmin = as("SUPER_ADMIN");
    /** Only letters, so that the search finds it as one word. */
    private final String unique = UUID.randomUUID().toString().replaceAll("[^a-f]", "") + "zq";

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onlyAdministratorsManageThem() throws Exception {
        for (String path : List.of("/api/v1/admin/categories", "/api/v1/admin/regions", "/api/v1/admin/destinations")) {
            http.perform(get(path)).andExpect(status().isUnauthorized());
            for (String role : List.of("MODERATOR", "SUPPORT", "FINANCE", "PROVIDER", "TRAVELER")) {
                http.perform(get(path).with(as(role))).andExpect(status().isForbidden());
                send(post(path), Map.of(), as(role)).andExpect(status().isForbidden());
                send(put(path + "/" + UUID.randomUUID()), Map.of(), as(role)).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void aCategoryIsAddedRenamedAndEnded() throws Exception {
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
        http.perform(get(path).with(admin)).andExpect(jsonPath("$[?(@.id == '" + id + "')]").isEmpty());
        send(put(path + "/" + id), Map.of("version", 2, "content", category("Back", true)), admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RECORD_ENDED"));
        http.perform(get("/api/v1/activities/" + activity)).andExpect(status().isOk());
        aPublicActivityKeepsTheEndedOneButNoOtherCanTakeIt(activity, id);
        assertThat(jdbc.sql("SELECT action || ' ' || detail FROM audit_log WHERE target_id = ? ORDER BY occurred_at")
                .param(id.toString()).query(String.class).list()).containsExactly("CATEGORY_CREATED c-" + unique + ", " + TODAY + "..",
                "CATEGORY_CHANGED c-" + unique + ", " + TODAY + "..", "CATEGORY_CHANGED c-" + unique + ", " + TODAY + ".." + TODAY);
        isRestored("categories", id);
        http.perform(get("/api/v1/categories")).andExpect(jsonPath("$[?(@.id == '" + id + "')].nameFr").value("Renamed" + unique));
    }

    @Test
    void aDestinationIsAddedRenamedAndEnded() throws Exception {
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
        isRestored("destinations", id);
        http.perform(get("/api/v1/destinations/" + slug)).andExpect(status().isOk());
        send(put(path + "/" + UUID.randomUUID()), Map.of("version", 0, "content", destination("X", true)), admin)
                .andExpect(status().isNotFound());
    }

    @Test
    void aRegionIsSeenOnceSomethingCanBeDoneThere() throws Exception {
        String path = "/api/v1/admin/regions";
        String slug = "r-" + unique;
        Map<String, Object> texts = region("Coast" + unique, true);
        String created = send(post(path), Map.of("slug", slug, "content", texts), admin).andExpect(status().isCreated())
                .andExpect(jsonPath("$.shown").value(false)).andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(json.readTree(created).path("id").asString());
        send(post(path), Map.of("slug", slug, "content", texts), admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADDRESS_TAKEN"));
        String it = "$[?(@.id == '" + id + "')]";
        http.perform(get("/api/v1/regions")).andExpect(status().isOk()).andExpect(jsonPath(it).isEmpty());
        http.perform(get("/api/v1/regions/" + slug)).andExpect(status().isNotFound());

        Map<String, Object> inside = destination("Inside" + unique, true);
        inside.put("regionId", id.toString());
        String place = send(post("/api/v1/admin/destinations"), Map.of("slug", "i-" + unique, "content", inside), admin)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.regionId").value(id.toString())).andReturn().getResponse().getContentAsString();
        UUID destination = UUID.fromString(json.readTree(place).path("id").asString());
        http.perform(get("/api/v1/regions/" + slug)).andExpect(status().isNotFound());
        UUID activity = published(UUID.fromString("11111111-0000-0000-0000-000000000001"), destination);
        http.perform(get("/api/v1/regions")).andExpect(jsonPath(it + ".nameFr").value("Coast" + unique));
        http.perform(get("/api/v1/regions/" + slug)).andExpect(status().isOk()).andExpect(jsonPath("$.summaryEn").value("A port"));
        assertThat(search("Coast" + unique)).as("the name of the region finds it").contains(activity.toString());
        http.perform(get("/api/v1/activities").param("regionId", id.toString())).andExpect(jsonPath("$.items.length()").value(1));

        // Nothing of a suspended provider is seen, so the region is empty again.
        UUID provider = jdbc.sql("SELECT provider_id FROM activity WHERE id = ?").param(activity).query(UUID.class).single();
        jdbc.sql("INSERT INTO provider_copy (provider_id, business_name, status, version) VALUES (?, 'Away', 'SUSPENDED', 1)").param(provider).update();
        http.perform(get("/api/v1/regions/" + slug)).andExpect(status().isNotFound());
        jdbc.sql("UPDATE provider_copy SET status = 'ACTIVE' WHERE provider_id = ?").param(provider).update();

        send(put(path + "/" + id), Map.of("version", 0, "content", region("Coast" + unique, false)), admin).andExpect(status().isOk());
        http.perform(get("/api/v1/regions/" + slug)).andExpect(status().isNotFound());
        http.perform(get("/api/v1/destinations/i-" + unique)).andExpect(status().isOk());
        Map<String, Object> other = destination("Other" + unique, true);
        other.put("regionId", id.toString());
        send(post("/api/v1/admin/destinations"), Map.of("slug", "o-" + unique, "content", other), admin)
                .andExpect(jsonPath("$.code").value("REGION_UNAVAILABLE"));
        send(put("/api/v1/admin/destinations/" + destination), Map.of("version", 0, "content", inside), admin).andExpect(status().isOk());
        other.remove("regionId");
        send(post("/api/v1/admin/destinations"), Map.of("slug", "o-" + unique, "content", other), admin).andExpect(status().isBadRequest());
        isRestored("regions", id);
        http.perform(get("/api/v1/regions/" + slug)).andExpect(status().isOk());
        assertThat(jdbc.sql("SELECT count(*) FROM record_history WHERE table_name = 'region' AND row_id = ?").param(id.toString())
                .query(Integer.class).single()).isEqualTo(2);
    }

    @Test
    void itBeginsAndEndsByItself() throws Exception {
        String path = "/api/v1/admin/categories";
        Map<String, Object> later = category("Later", true);
        later.put("validFrom", TODAY.plusDays(1).toString());
        String created = send(post(path), Map.of("code", "l-" + unique, "content", later), admin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String it = "$[?(@.id == '" + json.readTree(created).path("id").asString() + "')]";
        http.perform(get("/api/v1/categories")).andExpect(jsonPath(it).isEmpty());
        http.perform(get(path).with(admin)).andExpect(jsonPath(it).isNotEmpty());

        // The same row a day later, and on its last day.
        jdbc.sql("UPDATE category SET valid_from = ?, valid_to = ? WHERE code = ?").params(TODAY, TODAY.plusDays(1), "l-" + unique).update();
        http.perform(get("/api/v1/categories")).andExpect(jsonPath(it).isNotEmpty());
        http.perform(get(ARCHIVE + "categories").with(superAdmin)).andExpect(jsonPath(it).isEmpty());
        jdbc.sql("UPDATE category SET valid_from = ?, valid_to = ? WHERE code = ?").params(TODAY.minusDays(1), TODAY, "l-" + unique).update();
        http.perform(get("/api/v1/categories")).andExpect(jsonPath(it).isEmpty());
        http.perform(get(ARCHIVE + "categories").with(superAdmin)).andExpect(jsonPath(it).isNotEmpty());

        later.put("validTo", TODAY.toString());
        send(post(path), Map.of("code", "m-" + unique, "content", later), admin).andExpect(status().isBadRequest());
    }

    private void isRestored(String kind, UUID id) throws Exception {
        String restore = ARCHIVE + kind + "/" + id + "/restore";
        http.perform(get(ARCHIVE + kind).with(admin)).andExpect(status().isForbidden());
        send(post(restore), Map.of("reason", "x"), admin).andExpect(status().isForbidden());
        http.perform(get(ARCHIVE + kind).with(superAdmin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].validTo").value(TODAY.toString()));
        send(post(restore), Map.of("reason", " "), superAdmin).andExpect(status().isBadRequest());
        send(post(restore), Map.of("reason", "Asked by the owner"), superAdmin).andExpect(status().isNoContent());
        send(post(restore), Map.of("reason", "Twice"), superAdmin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_ENDED"));
        send(post(ARCHIVE + kind + "/" + UUID.randomUUID() + "/restore"), Map.of("reason", "x"), superAdmin).andExpect(status().isNotFound());
        assertThat(jdbc.sql("SELECT detail FROM audit_log WHERE target_id = ? AND action LIKE '%_RESTORED'").param(id.toString())
                .query(String.class).list()).containsExactly("Asked by the owner");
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

    private static Map<String, Object> category(String name, boolean goesOn) {
        Map<String, Object> content = new HashMap<>(Map.of("nameFr", name, "nameAr", "اسم", "nameEn", name, "sortOrder", 900));
        if (!goesOn) {
            content.put("validTo", TODAY.toString());
        }
        return content;
    }

    private static Map<String, Object> region(String name, boolean goesOn) {
        Map<String, Object> content = category(name, goesOn);
        content.putAll(Map.of("summaryFr", "Un port", "summaryAr", "ميناء", "summaryEn", "A port"));
        return content;
    }

    private static Map<String, Object> destination(String name, boolean goesOn) {
        Map<String, Object> content = region(name, goesOn);
        content.putAll(Map.of("governorate", "Nabeul",
                "regionId", CAP_BON, "latitude", 37.2, "longitude", 9.8));
        return content;
    }

    private void aPublicActivityKeepsTheEndedOneButNoOtherCanTakeIt(UUID activity, UUID category) {
        UUID provider = jdbc.sql("SELECT provider_id FROM activity WHERE id = ?").param(activity).query(UUID.class).single();
        ActivitySamples.signIn(UUID.randomUUID(), provider);
        var work = editor.get(activity);
        var saved = editor.save(activity, work.version(), work.live());
        editor.submit(activity, saved.version());
        var draft = editor.create(ActivitySamples.emptyDraft());
        ActivityContent sample = ActivitySamples.emptyDraft();
        assertThatThrownBy(() -> editor.save(draft.id(), draft.version(), new ActivityContent(category, sample.destinationId(),
                null, null, null, null, null, null, null, sample.languages(), sample.tags(), sample.originalLanguage(), sample.texts(),
                sample.photos(), null, null, null))).hasMessageContaining("category");
        SecurityContextHolder.clearContext();
    }

    private UUID published(UUID category, UUID destination) {
        ActivitySamples.signIn(UUID.randomUUID(), UUID.randomUUID());
        var draft = editor.create(ActivitySamples.emptyDraft());
        ActivityContent sample = ActivitySamples.content("Outing", ActivitySamples.photo(jdbc, draft.id()));
        var ready = editor.save(draft.id(), draft.version(), new ActivityContent(category, destination, sample.durationMinutes(),
                sample.minParticipants(), sample.maxParticipants(), sample.priceAmount(), null, null, sample.cancellationPolicy(),
                sample.languages(), sample.tags(), sample.originalLanguage(), sample.texts(), sample.photos(), null, null, null));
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
