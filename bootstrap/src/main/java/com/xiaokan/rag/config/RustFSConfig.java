package com.xiaokan.rag.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;


@Configuration
public class RustFSConfig {


    @Bean
    public S3Client s3Client(@Value("${rustfs.url}") String url,
                             @Value("${rustfs.access-key}") String accessKey,
                             @Value("${rustfs.secret-key}") String secretKey) {
        return S3Client.builder()
                .endpointOverride(URI.create(url)) // RustFS S3 API address
                .region(Region.US_EAST_1) // RustFS default region
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)
                        )
                )
                .forcePathStyle(true)
                .build();
    }

    @Bean
    public S3Presigner s3Presigner(@Value("${rustfs.url}") String url,
                                   @Value("${rustfs.access-key}") String accessKey,
                                   @Value("${rustfs.secret-key}") String secretKey) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(url))
                .region(Region.US_EAST_1)
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)
                        )
                )
                .serviceConfiguration(
                        S3Configuration.builder().pathStyleAccessEnabled(true).build()
                )
                .build();
    }
}
