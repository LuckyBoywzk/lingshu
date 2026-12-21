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
     * 删除存储桶
     * @param collectionName 存储桶名称
     */
    void deleteBucket(String collectionName);

    /**
     * 上传文件
     *
     * @param file 文件
     * @param bucketName 存储桶名称
     * @return 上传结果
     */
    FileUploadResult upload(MultipartFile file, String bucketName);

    /**
     * 上传原始字节（对象 key 由调用方指定）
     *
     * @param data        文件字节
     * @param key         对象 key
     * @param contentType 内容类型，可为 null
     * @param bucketName  存储桶名称
     */
    void uploadBytes(byte[] data, String key, String contentType, String bucketName);

    /**
     * 下载对象字节
     *
     * @param storageKey 存储键
     * @param bucketName 存储桶名称
     */
    byte[] download(String storageKey, String bucketName);

    /**
     * 获取对象的公开访问 URL（形如 {rustfs.url}/{bucket}/{key}，桶需开启公共读）
     */
    String getPublicUrl(String bucketName, String key);

    /**
     * 删除文件
     *
     * @param storageKey 存储键
     * @param bucketName 存储桶名称
     */
    void deleteFile(String storageKey, String bucketName);
}
