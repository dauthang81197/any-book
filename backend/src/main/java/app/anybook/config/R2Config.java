package app.anybook.config;

import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class R2Config {
    private static StaticCredentialsProvider creds(AppProps p) {
        return StaticCredentialsProvider.create(
                AwsBasicCredentials.create(p.r2().accessKey(), p.r2().secretKey()));
    }

    private static URI endpoint(AppProps p) {
        return URI.create("https://" + p.r2().accountId() + ".r2.cloudflarestorage.com");
    }

    @Bean
    S3Presigner presigner(AppProps p) {
        return S3Presigner.builder().region(Region.of("auto")).endpointOverride(endpoint(p))
                .credentialsProvider(creds(p))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean
    S3Client s3(AppProps p) {
        return S3Client.builder().region(Region.of("auto")).endpointOverride(endpoint(p))
                .credentialsProvider(creds(p))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }
}
