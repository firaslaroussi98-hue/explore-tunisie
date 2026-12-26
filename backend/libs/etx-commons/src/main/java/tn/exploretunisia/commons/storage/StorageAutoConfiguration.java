package tn.exploretunisia.commons.storage;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import software.amazon.awssdk.services.s3.S3Client;

/** Only for a service that names its bucket and brings the AWS client; the others stay without it. */
@AutoConfiguration
@ConditionalOnClass(S3Client.class)
@ConditionalOnProperty("etx.storage.bucket")
@EnableConfigurationProperties(StorageProperties.class)
@Import(StorageProblemHandler.class)
public class StorageAutoConfiguration {

    @Bean
    PrivateStorage privateStorage(StorageProperties properties) {
        return new S3PrivateStorage(properties);
    }
}
