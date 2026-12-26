package tn.exploretunisia.catalog.activity.adapter.out.images;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.catalog.activity.application.PhotoCopies;
import tn.exploretunisia.commons.storage.StorageUnavailableException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;

/** imgproxy reads the private bucket and removes what a camera adds, such as the place. */
@Component
@EnableConfigurationProperties(ImageProperties.class)
class ImgproxyCopies implements PhotoCopies {

    private static final int SMALL = 480;
    private static final int MEDIUM = 960;
    private static final int LARGE = 1600;
    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();

    private final ImageProperties properties;
    private final String bucket;
    private final byte[] key;
    private final byte[] salt;
    private final RestClient http;

    ImgproxyCopies(ImageProperties properties, @Value("${etx.storage.bucket}") String bucket) {
        this.properties = properties;
        this.bucket = bucket;
        this.key = HexFormat.of().parseHex(properties.key());
        this.salt = HexFormat.of().parseHex(properties.salt());
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(20_000);
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    @Override
    public Links links(String objectKey) {
        return new Links(properties.publicPath() + signed(objectKey, SMALL),
                properties.publicPath() + signed(objectKey, MEDIUM),
                properties.publicPath() + signed(objectKey, LARGE));
    }

    @Override
    public boolean canShow(String objectKey) {
        var address = properties.internalUrl().resolve(signed(objectKey, SMALL));
        int status;
        try {
            status = http.get().uri(address).exchange((request, response) -> response.getStatusCode().value());
        } catch (RestClientException ex) {
            throw new StorageUnavailableException(ex);
        }
        // 422: not an image, damaged, or too many pixels. Anything else is our problem, not the photo's.
        return switch (status) {
            case 200 -> true;
            case 422 -> false;
            default -> throw new StorageUnavailableException(
                    new IllegalStateException("imgproxy answered " + status));
        };
    }

    private String signed(String objectKey, int width) {
        String source = BASE64.encodeToString(("s3://" + bucket + "/" + objectKey).getBytes(StandardCharsets.UTF_8));
        // kcr:0, because imgproxy otherwise keeps the name of the photographer.
        String path = "/rs:fit:" + width + ":0/q:80/kcr:0/" + source + ".webp";
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            mac.update(salt);
            return "/" + BASE64.encodeToString(mac.doFinal(path.getBytes(StandardCharsets.UTF_8))) + path;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
