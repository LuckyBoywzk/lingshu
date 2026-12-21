package com.xiaokan.knowledge.service.impl;

import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.dto.FileUploadResult;
import com.xiaokan.knowledge.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultFileStorageService implements FileStorageService {

    private final S3Client s3Client;

    @Value("${rustfs.url}")
    private String rustfsUrl;

    @Override
    public void createBucket(String bucketName) {
        try {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
            log.info("创建 RustFS 桶成功：{}", bucketName);
        } catch (AwsServiceException | SdkClientException e) {
            log.error("创建 RustFS 桶失败，原因:{}", e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "创建 RustFS 桶失败");
        }
    }

    @Override
    public void deleteBucket(String bucketName) {
        try {
            s3Client.deleteBucket(DeleteBucketRequest.builder().bucket(bucketName).build());
            log.info("删除 RustFS 桶成功:{}", bucketName);
        } catch (AwsServiceException | SdkClientException e) {
            log.error("删除 RustFS 桶失败，原因:{}", e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), "删除 RustFS 桶失败");
        }
    }

    @Override
    public FileUploadResult upload(MultipartFile file, String bucketName) {
        String key = UUID.randomUUID() + "-" + file.getOriginalFilename();
        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("rag-upload-", "-" + file.getOriginalFilename());
            file.transferTo(tempFile);
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucketName)
                            .key(key)
                            .contentType(file.getContentType())
                            .build(),
                    tempFile
            );
            return new FileUploadResult(key);
        } catch (IOException | AwsServiceException | SdkClientException e) {
            log.error("文件上传失败,原因:{}", e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    @Override
    public void uploadBytes(byte[] data, String key, String contentType, String bucketName) {
        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("rag-bytes-", ".bin");
            Files.write(tempFile, data);
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucketName)
                            .key(key)
                            .contentType(contentType)
                            .build(),
                    tempFile
            );
        } catch (IOException | AwsServiceException | SdkClientException e) {
            log.error("字节上传失败, key: {}, 原因: {}", key, e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    @Override
    public byte[] download(String storageKey, String bucketName) {
        try {
            return s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(storageKey)
                    .build()).asByteArray();
        } catch (NoSuchKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "存储对象不存在: " + storageKey);
        } catch (AwsServiceException | SdkClientException e) {
            log.error("文件下载失败, key: {}, 原因: {}", storageKey, e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        }
    }

    @Override
    public String getPublicUrl(String bucketName, String key) {
        String base = rustfsUrl.endsWith("/") ? rustfsUrl.substring(0, rustfsUrl.length() - 1) : rustfsUrl;
        return base + "/" + bucketName + "/" + key;
    }

    @Override
    public void deleteFile(String storageKey, String bucketName) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(storageKey)
                    .build());
        } catch (AwsServiceException | SdkClientException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        }
    }
}
