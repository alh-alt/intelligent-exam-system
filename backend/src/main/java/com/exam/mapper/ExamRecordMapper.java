package com.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.exam.entity.ExamRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
 * 考试记录Mapper
 */
@Mapper
public interface ExamRecordMapper extends BaseMapper<ExamRecord> {

    /**
     * 统计学生考试数量
     */
    @Select("SELECT COUNT(*) FROM exam_record WHERE student_id = #{studentId} AND status = 'GRADED'")
    int countByStudentId(Long studentId);
}
