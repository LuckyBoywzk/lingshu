package com.xiaokan.knowledge.service;

import com.xiaokan.knowledge.dto.FileUploadResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储服务
 */
public interface FileStorageService {
    /**
     * 创建存储桶
     *
     * @param bucketName 存储桶名称
     */
    void createBucket(String bucketName);

    /**
     * 上传文件
     *
     * @param file 文件
     * @param bucketName 存储桶名称
     * @return 上传结果
     */
    FileUploadResult upload(MultipartFile file, String bucketName);

    /**
     * 删除文件
     *
     * @param storageKey 存储键
     * @param bucketName 存储桶名称
     */
    void deleteFile(String storageKey, String bucketName);
}
