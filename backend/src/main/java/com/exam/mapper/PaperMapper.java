package com.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.entity.Paper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
 * 试卷Mapper
 */
@Mapper
public interface PaperMapper extends BaseMapper<Paper> {

    /**
     * 统计试卷数量
     */
    @Select("SELECT COUNT(*) FROM paper")
    int countAll();
}
