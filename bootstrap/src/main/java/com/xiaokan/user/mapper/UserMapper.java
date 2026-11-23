package com.xiaokan.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.xiaokan.user.domain.entity.UserDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<UserDO> {
}
