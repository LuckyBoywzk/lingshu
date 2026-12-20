package com.xiaokan.knowledge.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.xiaokan.knowledge.dao.entity.EmbeddingDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 向量表 Mapper
 */
@Mapper
public interface EmbeddingMapper extends BaseMapper<EmbeddingDO> {
}
