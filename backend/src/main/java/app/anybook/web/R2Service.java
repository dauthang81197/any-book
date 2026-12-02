package app.anybook.web;

import app.anybook.config.AppProps;
import java.time.Duration;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** The bucket stays private: the browser only ever sees short-lived signed URLs. */
@Service
public class R2Service {
    private final S3Presigner presigner;
    private final S3Client s3;
    private final AppProps props;

    public R2Service(S3Presigner presigner, S3Client s3, AppProps props) {
        this.presigner = presigner;
        this.s3 = s3;
        this.props = props;
    }

    private Duration ttl() { return Duration.ofMinutes(props.r2().urlTtlMinutes()); }

    public String signedPut(String key) {
        var req = PutObjectRequest.builder().bucket(props.r2().bucket()).key(key)
                .contentType("application/pdf").build();
        return presigner.presignPutObject(b -> b.signatureDuration(ttl()).putObjectRequest(req)).url().toString();
    }

    public String signedGet(String key) {
        var req = GetObjectRequest.builder().bucket(props.r2().bucket()).key(key).build();
        return presigner.presignGetObject(b -> b.signatureDuration(ttl()).getObjectRequest(req)).url().toString();
    }

    public Long sizeOrNull(String key) {
        try {
            return s3.headObject(HeadObjectRequest.builder().bucket(props.r2().bucket()).key(key).build())
                    .contentLength();
        } catch (NoSuchKeyException e) {
            return null;
        }
    }

    public void delete(String key) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(props.r2().bucket()).key(key).build());
    }
}
