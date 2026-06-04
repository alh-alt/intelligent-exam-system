package com.exam.service;

import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exam.dto.QuestionDTO;
import com.exam.entity.PaperQuestion;
import com.exam.entity.Question;
import com.exam.exception.BusinessException;
import com.exam.mapper.PaperQuestionMapper;
import com.exam.mapper.QuestionMapper;
import com.exam.common.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.*;

/**
 * 题目服务
 */
@Service
public class QuestionService extends ServiceImpl<QuestionMapper, Question> {

    private static final Set<String> VALID_TYPES = Set.of("SINGLE", "MULTIPLE", "JUDGE", "FILL", "SHORT_ANSWER");
    private static final Set<String> VALID_DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");

    @Autowired
    private PaperQuestionMapper paperQuestionMapper;

    /**
     * 分页查询题目
     */
    public PageResult<Question> getPage(Integer page, Integer size, String type, String difficulty, String keyword) {
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(type)) {
            wrapper.eq(Question::getType, type);
        }
        if (StringUtils.hasText(difficulty)) {
            wrapper.eq(Question::getDifficulty, difficulty);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Question::getContent, keyword);
        }

        wrapper.orderByDesc(Question::getCreatedAt);

        Page<Question> pageResult = this.page(new Page<>(page, size), wrapper);

        return PageResult.of(
                pageResult.getRecords(),
                pageResult.getTotal(),
                pageResult.getPages(),
                pageResult.getCurrent(),
                pageResult.getSize()
        );
    }

    /**
     * 创建题目
     */
    public Question createQuestion(QuestionDTO dto, Long creatorId) {
        Question question = new Question();
        question.setType(dto.getType());
        question.setDifficulty(dto.getDifficulty());
        question.setContent(dto.getContent());
        question.setOptions(dto.getOptions());
        question.setAnswer(dto.getAnswer());
        question.setAnalysis(dto.getAnalysis());
        question.setScore(dto.getScore());
        question.setCreatorId(creatorId);

        this.save(question);
        return question;
    }

    /**
     * 更新题目
     */
    public Question updateQuestion(Long id, QuestionDTO dto) {
        Question question = this.getById(id);
        if (question == null) {
            throw new BusinessException("题目不存在");
        }

        question.setType(dto.getType());
        question.setDifficulty(dto.getDifficulty());
        question.setContent(dto.getContent());
        question.setOptions(dto.getOptions());
        question.setAnswer(dto.getAnswer());
        question.setAnalysis(dto.getAnalysis());
        question.setScore(dto.getScore());

        this.updateById(question);
        return question;
    }

    /**
     * 删除题目（增加引用检查）
     */
    public void deleteQuestion(Long id) {
        Question question = this.getById(id);
        if (question == null) {
            throw new BusinessException("题目不存在");
        }

        // 检查题目是否被试卷引用
        LambdaQueryWrapper<PaperQuestion> pqWrapper = new LambdaQueryWrapper<>();
        pqWrapper.eq(PaperQuestion::getQuestionId, id);
        long refCount = paperQuestionMapper.selectCount(pqWrapper);
        if (refCount > 0) {
            throw new BusinessException("该题目已被 " + refCount + " 份试卷引用，无法删除。请先从试卷中移除该题目");
        }

        this.removeById(id);
    }

    /**
     * 统计题型分布（缓存结果）
     */
    @org.springframework.cache.annotation.Cacheable(value = "questionStats", key = "'typeStats'")
    public List<Map<String, Object>> countByType() {
        return this.baseMapper.countByType();
    }

    /**
     * 统计难度分布（缓存结果）
     */
    @org.springframework.cache.annotation.Cacheable(value = "questionStats", key = "'difficultyStats'")
    public List<Map<String, Object>> countByDifficulty() {
        return this.baseMapper.countByDifficulty();
    }

    // ========== 批量导入相关 ==========

    /**
     * 生成导入模板Excel
     */
    public byte[] generateTemplate() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // Hutool 5.8.x: true = xlsx格式
        ExcelWriter writer = ExcelUtil.getWriter(true);

        // 设置Sheet名称
        writer.renameSheet("题目导入模板");

        // 设置表头
        writer.writeHeadRow(Arrays.asList("题型", "难度", "题干", "选项", "答案", "解析", "分值"));

        // 写入示例数据
        writer.writeRow(Arrays.asList("SINGLE", "EASY", "Java中哪个关键字用于定义类？", "A. interface, B. class, C. struct, D. type", "B", "class是定义类的关键字", 5));
        writer.writeRow(Arrays.asList("MULTIPLE", "MEDIUM", "以下哪些是面向对象的特性？", "A. 封装, B. 继承, C. 多态, D. 递归", "ABC", "封装、继承、多态是面向对象的三大特性", 10));
        writer.writeRow(Arrays.asList("JUDGE", "EASY", "Java支持多继承。", "", "错误", "Java只支持单继承，但可以实现多个接口", 5));
        writer.writeRow(Arrays.asList("FILL", "MEDIUM", "Java中用于输出信息到控制台的方法是____。", "", "System.out.println()", "", 5));
        writer.writeRow(Arrays.asList("SHORT_ANSWER", "HARD", "简述Java中异常处理的机制。", "", "try-catch-finally", "Java通过try-catch-finally来处理异常", 10));

        // 设置列宽
        writer.setColumnWidth(0, 15);
        writer.setColumnWidth(1, 12);
        writer.setColumnWidth(2, 40);
        writer.setColumnWidth(3, 50);
        writer.setColumnWidth(4, 15);
        writer.setColumnWidth(5, 40);
        writer.setColumnWidth(6, 10);

        writer.flush(out);
        writer.close();
        return out.toByteArray();
    }

    /**
     * 解析Excel并校验，返回预览结果
     */
    public Map<String, Object> parseImportExcel(InputStream inputStream) {
        ExcelReader reader = ExcelUtil.getReader(inputStream);
        // 从第2行开始读（跳过表头，0-indexed的第1行）
        List<List<Object>> rows = reader.read(1, -1);

        List<Map<String, Object>> resultList = new ArrayList<>();
        int validCount = 0;
        int errorCount = 0;

        for (int i = 0; i < rows.size(); i++) {
            List<Object> row = rows.get(i);
            int rowNum = i + 2; // Excel行号（表头是第1行）

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rowNum", rowNum);

            List<String> errors = new ArrayList<>();

            // 读取各列
            String type = getCellString(row, 0);
            String difficulty = getCellString(row, 1);
            String content = getCellString(row, 2);
            String optionsStr = getCellString(row, 3);
            String answer = getCellString(row, 4);
            String analysis = getCellString(row, 5);
            Double score = getCellDouble(row, 6);

            item.put("type", type);
            item.put("difficulty", difficulty);
            item.put("content", content);
            item.put("optionsStr", optionsStr);
            item.put("answer", answer);
            item.put("analysis", analysis);
            item.put("score", score);

            // 校验
            if (!StringUtils.hasText(type)) {
                errors.add("题型不能为空");
            } else if (!VALID_TYPES.contains(type.toUpperCase())) {
                errors.add("题型无效，应为 SINGLE/MULTIPLE/JUDGE/FILL/SHORT_ANSWER");
            }

            if (!StringUtils.hasText(difficulty)) {
                errors.add("难度不能为空");
            } else if (!VALID_DIFFICULTIES.contains(difficulty.toUpperCase())) {
                errors.add("难度无效，应为 EASY/MEDIUM/HARD");
            }

            if (!StringUtils.hasText(content)) {
                errors.add("题干不能为空");
            }

            // 选择题必须有选项
            String upperType = type != null ? type.toUpperCase() : "";
            if ("SINGLE".equals(upperType) || "MULTIPLE".equals(upperType)) {
                if (!StringUtils.hasText(optionsStr)) {
                    errors.add("选择题必须填写选项");
                }
            }

            if (!StringUtils.hasText(answer)) {
                errors.add("答案不能为空");
            }

            if (score == null || score <= 0) {
                errors.add("分值必须大于0");
            }

            // 解析选项
            List<String> options = null;
            if (StringUtils.hasText(optionsStr)) {
                options = new ArrayList<>();
                for (String opt : optionsStr.split("[,，]")) {
                    String trimmed = opt.trim();
                    if (!trimmed.isEmpty()) {
                        options.add(trimmed);
                    }
                }
            }

            item.put("options", options);
            item.put("valid", errors.isEmpty());
            item.put("errors", errors);

            if (errors.isEmpty()) {
                validCount++;
            } else {
                errorCount++;
            }

            resultList.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalRows", rows.size());
        result.put("validCount", validCount);
        result.put("errorCount", errorCount);
        result.put("rows", resultList);
        return result;
    }

    /**
     * 批量导入题目
     */
    public int batchImport(List<Map<String, Object>> rows, Long creatorId) {
        List<Question> questions = new ArrayList<>();

        for (Map<String, Object> row : rows) {
            Question q = new Question();
            q.setType(((String) row.get("type")).toUpperCase());
            q.setDifficulty(((String) row.get("difficulty")).toUpperCase());
            q.setContent((String) row.get("content"));
            q.setAnswer((String) row.get("answer"));
            q.setAnalysis((String) row.get("analysis"));
            q.setScore(row.get("score") instanceof Number ? ((Number) row.get("score")).doubleValue() : 5.0);
            q.setCreatorId(creatorId);

            // 处理选项
            Object optionsObj = row.get("options");
            if (optionsObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<String> options = (List<String>) optionsObj;
                q.setOptions(options.isEmpty() ? null : options);
            } else {
                q.setOptions(null);
            }

            questions.add(q);
        }

        if (!questions.isEmpty()) {
            this.saveBatch(questions, 500);
        }

        return questions.size();
    }

    /**
     * 获取单元格字符串值
     */
    private String getCellString(List<Object> row, int index) {
        if (index >= row.size()) return null;
        Object val = row.get(index);
        if (val == null) return null;
        String str = val.toString().trim();
        return str.isEmpty() ? null : str;
    }

    /**
     * 获取单元格数字值
     */
    private Double getCellDouble(List<Object> row, int index) {
        if (index >= row.size()) return null;
        Object val = row.get(index);
        if (val == null) return null;
        if (val instanceof Number) return ((Number) val).doubleValue();
        try {
            return Double.parseDouble(val.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
