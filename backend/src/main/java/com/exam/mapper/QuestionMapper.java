package com.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.entity.Question;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.Map;
import java.util.List;

/**
 * 题目Mapper
 */
@Mapper
public interface QuestionMapper extends BaseMapper<Question> {

    /**
     * 统计题型分布
     */
    @Select("SELECT type, COUNT(*) as count FROM question GROUP BY type")
    List<Map<String, Object>> countByType();

    /**
     * 统计难度分布
     */
    @Select("SELECT difficulty, COUNT(*) as count FROM question GROUP BY difficulty")
    List<Map<String, Object>> countByDifficulty();
}
