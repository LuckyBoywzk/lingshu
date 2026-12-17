package com.xiaokan.knowledge.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.common.UserContext;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.knowledge.controller.request.CreateKnowledgeRequest;
import com.xiaokan.knowledge.controller.request.KnowledgePageRequest;
import com.xiaokan.knowledge.controller.request.UpdateKnowledgeRequest;
import com.xiaokan.knowledge.controller.vo.KnowledgeVO;
import com.xiaokan.knowledge.dao.entity.KnowledgeBaseDO;
import com.xiaokan.knowledge.dao.mapper.KnowledgeBaseMapper;
import com.xiaokan.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl implements KnowledgeService {

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final S3Client s3Client;

    @Transactional
    @Override
    public String create(CreateKnowledgeRequest request) {
        if (StrUtil.isBlank(request.getName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "名称不能为空");
        }
        if (StrUtil.isBlank(request.getEmbeddingModel())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "嵌入模型标识不能为空");
        }
        if (StrUtil.isBlank(request.getCollectionName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "Collection 名称不能为空");
        }

        String name = request.getName().replaceAll("\\s+", "");

        Long count = knowledgeBaseMapper.selectCount(
                Wrappers.lambdaQuery(KnowledgeBaseDO.class)
                        .eq(KnowledgeBaseDO::getName, name)
                        .eq(KnowledgeBaseDO::getDeleted, 0)
        );

        if (count > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "知识库已存在");
        }

        KnowledgeBaseDO kbDO = KnowledgeBaseDO.builder()
                .name(request.getName())
                .embeddingModel(request.getEmbeddingModel())
                .collectionName(request.getCollectionName())
                .createBy(UserContext.get().getUsername())
                .build();

        knowledgeBaseMapper.insert(kbDO);

        String bucketName = request.getCollectionName();
        // 创建 RustFS 桶
        try {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
            log.info("创建 RustFS 桶成功：{}", bucketName);
        } catch (AwsServiceException | SdkClientException e) {
            log.error("创建 RustFS 桶失败,原因:{}", e.getMessage());
            throw new BusinessException(ErrorCode.INTERNAL_ERROR.getCode(), e.getMessage());
        }

        return kbDO.getId();
    }

    @Override
    public IPage<KnowledgeVO> list(KnowledgePageRequest request) {
        Page<KnowledgeBaseDO> page = new Page<>(request.getCurrent(), request.getSize());
        Page<KnowledgeBaseDO> kbPage = knowledgeBaseMapper.selectPage(page,
                Wrappers.lambdaQuery(KnowledgeBaseDO.class)
                        .and(w -> {
                            w.like(KnowledgeBaseDO::getName, request.getKeyword())
                                    .or()
                                    .like(KnowledgeBaseDO::getCollectionName, request.getKeyword());
                        })
                        .orderByDesc(KnowledgeBaseDO::getCreateTime)
        );

        return kbPage.convert(kbDO -> KnowledgeVO.builder()
                .id(kbDO.getId())
                .name(kbDO.getName())
                .collectionName(kbDO.getCollectionName())
                .embeddingModel(kbDO.getEmbeddingModel())
                .createBy(kbDO.getCreateBy())
                .createTime(kbDO.getCreateTime())
                .updateBy(kbDO.getUpdateBy())
                .updateTime(kbDO.getUpdateTime())
                .build()
        );
    }

    @Override
    public KnowledgeVO getInfo(String id) {
        KnowledgeBaseDO kbDO = knowledgeBaseMapper.selectById(id);
        if (kbDO == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "知识库不存在");
        }

        return KnowledgeVO.builder()
                .id(kbDO.getId())
                .name(kbDO.getName())
                .collectionName(kbDO.getCollectionName())
                .embeddingModel(kbDO.getEmbeddingModel())
                .createBy(kbDO.getCreateBy())
                .createTime(kbDO.getCreateTime())
                .updateBy(kbDO.getUpdateBy())
                .updateTime(kbDO.getUpdateTime())
                .build();
    }

    @Override
    public void rename(String id, UpdateKnowledgeRequest request) {
        KnowledgeBaseDO kbDO = knowledgeBaseMapper.selectById(id);
        if (kbDO == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "知识库不存在");
        }

        String name = request.getName().replaceAll("\\s+", "");
        Long count = knowledgeBaseMapper.selectCount(
                Wrappers.lambdaQuery(KnowledgeBaseDO.class)
                        .eq(KnowledgeBaseDO::getName, name)
                        .eq(KnowledgeBaseDO::getDeleted, 0)
        );
        if (count > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "知识库名称重复");
        }

        kbDO.setName(name);
        kbDO.setUpdateBy(UserContext.get().getUsername());
        knowledgeBaseMapper.updateById(kbDO);
    }

    @Override
    public void delete(String id) {
        int row = knowledgeBaseMapper.deleteById(id);
        if (row <= 0) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
