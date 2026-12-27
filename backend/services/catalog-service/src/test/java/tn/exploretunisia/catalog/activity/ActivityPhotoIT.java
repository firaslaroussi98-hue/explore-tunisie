package tn.exploretunisia.catalog.activity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoResponse;
import tn.exploretunisia.catalog.activity.adapter.in.web.dto.PhotoUploadResponse;
import tn.exploretunisia.catalog.activity.adapter.out.images.ImageProperties;
import tn.exploretunisia.catalog.activity.application.ActivityEditor;
import tn.exploretunisia.catalog.activity.application.ActivityPhotoService;
import tn.exploretunisia.catalog.activity.domain.ActivityDomainException;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.storage.PrivateStorage;
import tn.exploretunisia.testsupport.TestInfrastructure;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static tn.exploretunisia.catalog.activity.ActivitySamples.content;
import static tn.exploretunisia.catalog.activity.ActivitySamples.emptyDraft;
import static tn.exploretunisia.catalog.activity.ActivitySamples.signIn;

/** Photos on a real storage and a real imgproxy, including what an attacker would try. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class ActivityPhotoIT {

    private static final String JPEG = "image/jpeg";
    /** The EXIF tag that points to the position. */
    private static final String GPS_ENTRY = "\u0025\u0088\4\0";

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
        TestInfrastructure.storage(registry);
        TestInfrastructure.scanner(registry);
        TestInfrastructure.images(registry);
    }

    @Autowired
    private ActivityEditor editor;
    @Autowired
    private ActivityPhotoService photos;
    @Autowired
    private PrivateStorage storage;
    @Autowired
    private ImageProperties images;
    @Autowired
    private JdbcClient jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private UUID activity;

    @BeforeEach
    void aDraft() {
        signIn(UUID.randomUUID(), UUID.randomUUID());
        activity = editor.create(emptyDraft()).id();
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void travelersGetASmallerCopyWithoutThePlaceOrTheName() throws Exception {
        byte[] original = photoWithPlace();
        assertThat(text(original)).contains("Exif", "GPSLatitude", "Someone", GPS_ENTRY);
        PhotoResponse photo = upload(original, JPEG);

        HttpResponse<byte[]> copy = get(photo.small());
        assertThat(copy.statusCode()).isEqualTo(200);
        assertThat(copy.headers().firstValue("Content-Type")).hasValue("image/webp");
        String shown = text(copy.body());
        assertThat(shown).startsWith("RIFF").doesNotContain("XMP ", "GPSLatitude", "Someone");
        // The converter writes the size and the resolution in an EXIF block of its own, at the end of the file.
        assertThat(shown.substring(shown.lastIndexOf("EXIF"))).doesNotContain(GPS_ENTRY);

        URI direct = URI.create(storage.allowDownload("x", "x",
                Duration.ofMinutes(1)).toString().replaceAll("/x\\?.*", "/" + objectKey(photo.id())));
        assertThat(http.send(HttpRequest.newBuilder(direct).build(), HttpResponse.BodyHandlers.discarding()).statusCode())
                .as("the original is private").isEqualTo(403);
    }

    @Test
    void anAddressThatWeDidNotSignIsRefused() throws Exception {
        PhotoResponse photo = upload(photoWithPlace(), JPEG);
        assertThat(get(photo.small().replace("rs:fit:480", "rs:fit:481")).statusCode()).isEqualTo(403);
        assertThat(get(photo.small().replaceFirst("/images/[^/]+", "/images/unsafe")).statusCode()).isEqualTo(403);
    }

    @Test
    void aFileThatIsNotAPhotoIsRemoved() throws Exception {
        assertRefused("<script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII));
        byte[] onlyTheStart = new byte[2000];
        System.arraycopy(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}, 0, onlyTheStart, 0, 4);
        assertRefused(onlyTheStart);
        assertThatThrownBy(() -> photos.announce(activity, "image/svg+xml", 100)).isInstanceOf(ActivityDomainException.class);
        assertThatThrownBy(() -> photos.announce(activity, JPEG, 16 * 1024 * 1024)).isInstanceOf(ActivityDomainException.class);
    }

    @Test
    void someoneElseCannotAddPhotos() {
        PhotoUploadResponse upload = photos.announce(activity, JPEG, 10);
        signIn(UUID.randomUUID(), UUID.randomUUID());
        assertThatThrownBy(() -> photos.announce(activity, JPEG, 10)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> photos.complete(activity, upload.id())).isInstanceOf(ResourceNotFoundException.class);
        UUID own = editor.create(emptyDraft()).id();
        assertThatThrownBy(() -> photos.complete(own, upload.id())).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void uploadsAreLimited() {
        assertThatThrownBy(() -> {
            for (int i = 0; i < 100; i++) {
                photos.announce(activity, JPEG, 10);
            }
        }).isInstanceOf(ActivityDomainException.class).hasMessageContaining("Too many");
    }

    @Test
    void unusedAndUnfinishedPhotosGoAndUsedOnesStay() throws Exception {
        byte[] file = photoWithPlace();
        PhotoResponse used = upload(file, JPEG);
        PhotoResponse unused = upload(file, JPEG);
        PhotoUploadResponse unfinished = photos.announce(activity, JPEG, file.length);
        put(unfinished, file, JPEG);
        String unusedKey = objectKey(unused.id());
        String uploadKey = jdbc.sql("SELECT upload_key FROM activity_photo WHERE id = ?").param(unfinished.id())
                .query(String.class).single();
        editor.save(activity, editor.get(activity).version(), content("With a photo", used.id()));

        photos.cleanUp();
        assertThat(rows()).as("all are recent").isEqualTo(3);
        jdbc.sql("UPDATE activity_photo SET created_at = now() - interval '25 hours' WHERE activity_id = ?")
                .param(activity).update();
        photos.cleanUp();
        assertThat(rows()).isOne();
        assertThat(storage.size(objectKey(used.id()))).isPresent();
        assertThat(storage.size(unusedKey)).isEmpty();
        assertThat(storage.size(uploadKey)).isEmpty();
    }

    private void assertRefused(byte[] file) throws Exception {
        PhotoUploadResponse upload = photos.announce(activity, JPEG, file.length);
        String key = objectKey(upload.id());
        assertThat(put(upload, file, JPEG)).isEqualTo(200);
        assertThatThrownBy(() -> photos.complete(activity, upload.id())).isInstanceOf(ActivityDomainException.class);
        assertThat(storage.size(key)).isEmpty();
        assertThat(editor.get(activity).photos()).isEmpty();
    }

    private PhotoResponse upload(byte[] file, String type) throws Exception {
        PhotoUploadResponse upload = photos.announce(activity, type, file.length);
        assertThat(put(upload, file, type)).isEqualTo(200);
        return photos.complete(activity, upload.id());
    }

    private int put(PhotoUploadResponse upload, byte[] file, String type) throws Exception {
        return http.send(HttpRequest.newBuilder(upload.url()).header("Content-Type", type)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(file)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private HttpResponse<byte[]> get(String address) throws Exception {
        URI internal = images.internalUrl().resolve(address.substring(images.publicPath().length()));
        return http.send(HttpRequest.newBuilder(internal).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private String objectKey(UUID photo) {
        return jdbc.sql("SELECT object_key FROM activity_photo WHERE id = ?").param(photo).query(String.class).single();
    }

    private long rows() {
        return jdbc.sql("SELECT count(*) FROM activity_photo WHERE activity_id = ?").param(activity)
                .query(Long.class).single();
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    /** A JPEG with the name of its author, and the position in both places where phones write it: EXIF and XMP. */
    private static byte[] photoWithPlace() throws Exception {
        ByteArrayOutputStream plain = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB), "jpeg", plain);
        byte[] exif = ("Exif\0\0II*\0\10\0\0\0" + "\2\0" + ";\1\2\0\10\0\0\0\46\0\0\0" + GPS_ENTRY + "\1\0\0\0\56\0\0\0"
                + "\0\0\0\0" + "Someone\0"
                + "\1\0" + "\1\0\2\0\2\0\0\0N\0\0\0" + "\0\0\0\0").getBytes(StandardCharsets.ISO_8859_1);
        byte[] xmp = ("http://ns.adobe.com/xap/1.0/\0<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF "
                + "xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"><rdf:Description rdf:about=\"\" "
                + "xmlns:exif=\"http://ns.adobe.com/exif/1.0/\" exif:GPSLatitude=\"37,2.9N\"/></rdf:RDF></x:xmpmeta>")
                .getBytes(StandardCharsets.ISO_8859_1);
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(plain.toByteArray(), 0, 2);
        for (byte[] segment : new byte[][]{exif, xmp}) {
            int length = segment.length + 2;
            file.write(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length});
            file.write(segment);
        }
        file.write(plain.toByteArray(), 2, plain.size() - 2);
        return file.toByteArray();
    }
}
