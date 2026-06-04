package com.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.entity.AnswerRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 答题记录Mapper
 */
@Mapper
public interface AnswerRecordMapper extends BaseMapper<AnswerRecord> {
}
