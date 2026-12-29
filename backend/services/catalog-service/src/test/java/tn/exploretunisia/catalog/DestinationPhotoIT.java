package tn.exploretunisia.catalog;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.exploretunisia.catalog.destination.application.DestinationPhotos;
import tn.exploretunisia.commons.storage.PrivateStorage;
import tn.exploretunisia.testsupport.TestInfrastructure;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** An administrator gives a new destination its photos, on a real storage and a real imgproxy. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class DestinationPhotoIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
        TestInfrastructure.storage(registry);
        TestInfrastructure.scanner(registry);
        TestInfrastructure.images(registry);
    }

    @Autowired
    private MockMvc http;
    @Autowired
    private JsonMapper json;
    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private PrivateStorage storage;
    @Autowired
    private DestinationPhotos photos;

    private final RequestPostProcessor admin = as("ADMIN");
    private final String slug = "p-" + UUID.randomUUID();

    @Test
    void theFirstPhotoIsTheCoverAndSaysWhoMadeIt() throws Exception {
        UUID place = destination();
        UUID second = added(place, content("Second", 2)), first = added(place, content("First", 1));
        http.perform(get("/api/v1/destinations/" + slug)).andExpect(jsonPath("$.photos.length()").value(2))
                .andExpect(jsonPath("$.photos[0].id").value(first.toString())).andExpect(jsonPath("$.photos[0].altEn").value("First"))
                .andExpect(jsonPath("$.photos[0].author").value("Amel")).andExpect(jsonPath("$.photos[0].licence").value("CC BY 4.0"));
        http.perform(get("/api/v1/destinations")).andExpect(jsonPath("$[?(@.slug == '" + slug + "')].photos.length()").value(2));

        String photo = path(place) + "/" + second;
        send(put(photo), Map.of("version", 0, "content", content("Old page", 0)), admin).andExpect(status().isConflict());
        long version = jdbc.sql("SELECT version FROM destination_photo WHERE id = ?").param(second).query(Long.class).single();
        send(put(photo), Map.of("version", version, "content", content("Now first", 0)), admin).andExpect(status().isOk());
        http.perform(get("/api/v1/destinations/" + slug)).andExpect(jsonPath("$.photos[0].altEn").value("Now first"));

        http.perform(delete(photo).with(admin)).andExpect(status().isNoContent());
        http.perform(delete(photo).with(admin)).andExpect(status().isNotFound());
        http.perform(get(path(place)).with(admin)).andExpect(jsonPath("$.length()").value(1));
        assertThat(jdbc.sql("SELECT count(*) FROM destination_photo WHERE destination_id = ?").param(place).query(Long.class).single())
                .as("nothing is deleted").isEqualTo(2);
        assertThat(jdbc.sql("SELECT action FROM audit_log WHERE target_id = ? AND action LIKE '%PHOTO%' ORDER BY occurred_at").param(place.toString())
                .query(String.class).list()).containsExactly("DESTINATION_PHOTO_ADDED", "DESTINATION_PHOTO_ADDED", "DESTINATION_PHOTO_CHANGED",
                "DESTINATION_PHOTO_REMOVED");
    }

    @Test
    void onlyAPhotoIsAcceptedAndOnlyFromAnAdministrator() throws Exception {
        UUID place = destination();
        for (String role : List.of("PROVIDER", "MODERATOR", "SUPPORT", "FINANCE", "TRAVELER")) {
            http.perform(get(path(place)).with(as(role))).andExpect(status().isForbidden());
            send(post(path(place)), Map.of(), as(role)).andExpect(status().isForbidden());
            http.perform(delete(path(place) + "/" + UUID.randomUUID()).with(as(role))).andExpect(status().isForbidden());
        }
        byte[] script = "<script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII);
        JsonNode upload = announce(place, script.length, content("Script", 1));
        assertThat(upload(upload, script)).isEqualTo(200);
        String complete = path(place) + "/" + upload.path("id").asString() + "/complete";
        http.perform(post(complete).with(admin)).andExpect(status().is4xxClientError()).andExpect(jsonPath("$.code").value("INVALID_PHOTO"));
        http.perform(get("/api/v1/destinations/" + slug)).andExpect(jsonPath("$.photos").isEmpty());

        UUID other = UUID.randomUUID();
        send(post(path(other)), announcement(10, content("X", 1)), admin).andExpect(status().isNotFound());
        for (String link : List.of("http://a.tn", "javascript:alert(1)", "https://a.tn/\"onclick", "x")) {
            Map<String, Object> wrong = content("X", 1);
            wrong.put("licenceUrl", link);
            send(post(path(place)), announcement(10, wrong), admin).andExpect(status().isBadRequest());
        }
        Map<String, Object> silent = content("X", 1);
        silent.remove("author");
        send(post(path(place)), announcement(10, silent), admin).andExpect(status().isBadRequest());
    }

    @Test
    void whatWasNotFinishedIsCleanedUp() throws Exception {
        UUID place = destination();
        UUID good = added(place, content("Good", 1));
        byte[] file = jpeg();
        JsonNode upload = announce(place, file.length, content("Forgotten", 2));
        upload(upload, file);
        UUID forgotten = UUID.fromString(upload.path("id").asString());
        String key = jdbc.sql("SELECT upload_key FROM destination_photo WHERE id = ?").param(forgotten).query(String.class).single();
        jdbc.sql("UPDATE destination_photo SET created_at = now() - interval '2 hours' WHERE destination_id = ?").param(place).update();
        photos.cleanUp();
        assertThat(storage.size(key)).isEmpty();
        assertThat(jdbc.sql("SELECT id FROM destination_photo WHERE destination_id = ? AND upload_removed").param(place).query(UUID.class).list())
                .containsExactly(good);
        assertThat(jdbc.sql("SELECT count(*) FROM destination_photo WHERE id = ?").param(forgotten).query(Long.class).single()).isZero();
    }

    private UUID added(UUID place, Map<String, Object> content) throws Exception {
        byte[] file = jpeg();
        JsonNode upload = announce(place, file.length, content);
        assertThat(upload(upload, file)).isEqualTo(200);
        String id = upload.path("id").asString();
        http.perform(post(path(place) + "/" + id + "/complete").with(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.large").exists());
        return UUID.fromString(id);
    }

    private JsonNode announce(UUID place, int size, Map<String, Object> content) throws Exception {
        return json.readTree(send(post(path(place)), announcement(size, content), admin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static Map<String, Object> announcement(int size, Map<String, Object> content) {
        return Map.of("contentType", "image/jpeg", "sizeBytes", size, "content", content);
    }

    private static int upload(JsonNode upload, byte[] file) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create(upload.path("url").asString())).header("Content-Type", "image/jpeg")
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(file)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }

    private static byte[] jpeg() throws Exception {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB), "jpeg", file);
        return file.toByteArray();
    }

    private static Map<String, Object> content(String alt, int order) {
        return new HashMap<>(Map.of("altFr", alt, "altAr", "صورة", "altEn", alt, "author", "Amel", "licence", "CC BY 4.0",
                "licenceUrl", "https://creativecommons.org/licenses/by/4.0/", "sortOrder", order));
    }

    private UUID destination() throws Exception {
        Map<String, Object> content = Map.of("nameFr", "Lieu", "nameAr", "مكان", "nameEn", "Place", "summaryFr", "x", "summaryAr", "x",
                "summaryEn", "x", "sortOrder", 900, "regionId", "33333333-0000-0000-0000-000000000002");
        String created = send(post("/api/v1/admin/destinations"), Map.of("slug", slug, "content", content), admin).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(created).path("id").asString());
    }

    private static String path(UUID place) {
        return "/api/v1/admin/destinations/" + place + "/photos";
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Object body, RequestPostProcessor who) throws Exception {
        return http.perform(request.with(who).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private static RequestPostProcessor as(String role) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
