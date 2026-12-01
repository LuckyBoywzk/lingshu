package com.xiaokan.rag.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.xiaokan.rag.dao.entity.ConversationDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ConversationMapper extends BaseMapper<ConversationDO> {
}
