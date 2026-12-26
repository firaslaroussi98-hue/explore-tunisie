package tn.exploretunisia.identity.provider.adapter.out.storage;

import jakarta.annotation.PreDestroy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import tn.exploretunisia.identity.provider.application.DocumentStorage;
import tn.exploretunisia.identity.provider.application.StorageUnavailableException;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Supplier;

/** Any storage with the S3 interface: SeaweedFS here, a hosted one in production. */
@Component
@EnableConfigurationProperties(StorageProperties.class)
class S3DocumentStorage implements DocumentStorage {

    private final S3Client client;
    private final S3Presigner presigner;
    private final String bucket;

    S3DocumentStorage(StorageProperties properties) {
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.accessKey(), properties.secretKey()));
        // The region is part of the signature; storages outside AWS accept any.
        Region region = Region.US_EAST_1;
        this.bucket = properties.bucket();
        this.client = S3Client.builder()
                .endpointOverride(properties.endpoint())
                .region(region)
                .credentialsProvider(credentials)
                .forcePathStyle(true)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(2)).socketTimeout(Duration.ofSeconds(10)))
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(20)))
                .build();
        this.presigner = S3Presigner.builder()
                .endpointOverride(properties.publicEndpoint())
                .region(region)
                .credentialsProvider(credentials)
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    /** Size and type are signed: the storage refuses a file that is larger than announced. */
    @Override
    public Upload allowUpload(String key, String contentType, long sizeBytes, Duration validity) {
        var signed = presigner.presignPutObject(p -> p.signatureDuration(validity)
                .putObjectRequest(r -> r.bucket(bucket).key(key).contentType(contentType).contentLength(sizeBytes)));
        return new Upload(URI.create(signed.url().toString()), Map.of("Content-Type", contentType));
    }

    /** Always as an attachment, so a prepared file never runs in the browser of a moderator. */
    @Override
    public URI allowDownload(String key, String fileName, Duration validity) {
        return URI.create(presigner.presignGetObject(p -> p.signatureDuration(validity)
                .getObjectRequest(r -> r.bucket(bucket).key(key)
                        .responseContentDisposition("attachment; filename=\"" + fileName + "\"")
                        .responseCacheControl("no-store"))).url().toString());
    }

    @Override
    public OptionalLong size(String key) {
        return call(() -> {
            try {
                return OptionalLong.of(client.headObject(r -> r.bucket(bucket).key(key)).contentLength());
            } catch (NoSuchKeyException ex) {
                return OptionalLong.empty();
            }
        });
    }

    @Override
    public byte[] firstBytes(String key, int count) {
        return call(() -> client.getObjectAsBytes(r -> r.bucket(bucket).key(key).range("bytes=0-" + (count - 1)))
                .asByteArray());
    }

    @Override
    public void copy(String from, String to) {
        call(() -> client.copyObject(r -> r.sourceBucket(bucket).sourceKey(from)
                .destinationBucket(bucket).destinationKey(to)));
    }

    @Override
    public void delete(String key) {
        call(() -> client.deleteObject(r -> r.bucket(bucket).key(key)));
    }

    @PreDestroy
    void close() {
        client.close();
        presigner.close();
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (SdkException ex) {
            throw new StorageUnavailableException(ex);
        }
    }
}
