package com.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exam.entity.AiConversation;
import com.exam.entity.AiMessage;
import com.exam.exception.BusinessException;
import com.exam.mapper.AiConversationMapper;
import com.exam.mapper.AiMessageMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * AI 对话历史服务
 */
@Service
public class ConversationService extends ServiceImpl<AiConversationMapper, AiConversation> {

    @Autowired
    private AiMessageMapper messageMapper;

    /** 每个学生最多保留的对话数 */
    private static final int MAX_CONVERSATIONS = 50;

    /**
     * 获取学生的对话列表
     */
    public List<Map<String, Object>> listConversations(Long studentId) {
        LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiConversation::getStudentId, studentId);
        wrapper.orderByDesc(AiConversation::getUpdatedAt);
        wrapper.last("LIMIT " + MAX_CONVERSATIONS);
        List<AiConversation> list = this.list(wrapper);

        List<Map<String, Object>> result = new ArrayList<>();
        for (AiConversation conv : list) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", conv.getId());
            item.put("title", conv.getTitle());
            item.put("messageCount", conv.getMessageCount());
            item.put("createdAt", conv.getCreatedAt());
            item.put("updatedAt", conv.getUpdatedAt());

            // 获取最后一条消息作为预览
            LambdaQueryWrapper<AiMessage> msgWrapper = new LambdaQueryWrapper<>();
            msgWrapper.eq(AiMessage::getConversationId, conv.getId());
            msgWrapper.orderByDesc(AiMessage::getCreatedAt);
            msgWrapper.last("LIMIT 1");
            List<AiMessage> lastMsg = messageMapper.selectList(msgWrapper);
            if (!lastMsg.isEmpty()) {
                String preview = lastMsg.get(0).getContent();
                item.put("lastMessage", preview.length() > 50 ? preview.substring(0, 50) + "..." : preview);
            }
            result.add(item);
        }
        return result;
    }

    /**
     * 获取对话的所有消息
     */
    public List<AiMessage> getMessages(Long conversationId, Long studentId) {
        AiConversation conv = this.getById(conversationId);
        if (conv == null) {
            throw new BusinessException("对话不存在");
        }
        if (!conv.getStudentId().equals(studentId)) {
            throw new BusinessException(403, "无权查看此对话");
        }

        LambdaQueryWrapper<AiMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiMessage::getConversationId, conversationId);
        wrapper.orderByAsc(AiMessage::getCreatedAt);
        return messageMapper.selectList(wrapper);
    }

    /**
     * 创建新对话
     */
    @Transactional
    public AiConversation createConversation(Long studentId, String title) {
        // 限制对话总数
        LambdaQueryWrapper<AiConversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiConversation::getStudentId, studentId);
        long count = this.count(wrapper);
        if (count >= MAX_CONVERSATIONS) {
            // 删除最旧的对话
            wrapper.orderByAsc(AiConversation::getUpdatedAt);
            wrapper.last("LIMIT " + (count - MAX_CONVERSATIONS + 1));
            List<AiConversation> oldOnes = this.list(wrapper);
            for (AiConversation old : oldOnes) {
                // 级联删除消息
                LambdaQueryWrapper<AiMessage> msgWrapper = new LambdaQueryWrapper<>();
                msgWrapper.eq(AiMessage::getConversationId, old.getId());
                messageMapper.delete(msgWrapper);
                this.removeById(old.getId());
            }
        }

        AiConversation conv = new AiConversation();
        conv.setStudentId(studentId);
        conv.setTitle(title != null ? title : "新对话");
        conv.setMessageCount(0);
        this.save(conv);
        return conv;
    }

    /**
     * 保存消息到对话
     */
    @Transactional
    public void saveMessage(Long conversationId, Long studentId, String role, String content) {
        AiConversation conv = this.getById(conversationId);
        if (conv == null || !conv.getStudentId().equals(studentId)) {
            throw new BusinessException("对话不存在或无权操作");
        }

        AiMessage msg = new AiMessage();
        msg.setConversationId(conversationId);
        msg.setRole(role);
        msg.setContent(content);
        messageMapper.insert(msg);

        // 更新对话统计
        conv.setMessageCount((conv.getMessageCount() != null ? conv.getMessageCount() : 0) + 1);
        conv.setUpdatedAt(LocalDateTime.now());

        // 自动用第一条用户消息作为标题
        if ("user".equals(role) && ("新对话".equals(conv.getTitle()) || conv.getTitle() == null)) {
            String title = content.length() > 30 ? content.substring(0, 30) + "..." : content;
            conv.setTitle(title.replace("\n", " "));
        }

        this.updateById(conv);
    }

    /**
     * 批量保存消息
     */
    @Transactional
    public void saveMessages(Long conversationId, Long studentId, List<Map<String, String>> messages) {
        for (Map<String, String> msg : messages) {
            saveMessage(conversationId, studentId, msg.get("role"), msg.get("content"));
        }
    }

    /**
     * 更新对话标题
     */
    public void updateTitle(Long conversationId, Long studentId, String title) {
        AiConversation conv = this.getById(conversationId);
        if (conv == null || !conv.getStudentId().equals(studentId)) {
            throw new BusinessException("对话不存在或无权操作");
        }
        conv.setTitle(title);
        this.updateById(conv);
    }

    /**
     * 删除对话（级联删除消息）
     */
    @Transactional
    public void deleteConversation(Long conversationId, Long studentId) {
        AiConversation conv = this.getById(conversationId);
        if (conv == null) {
            throw new BusinessException("对话不存在");
        }
        if (!conv.getStudentId().equals(studentId)) {
            throw new BusinessException(403, "无权删除此对话");
        }

        // 删除消息
        LambdaQueryWrapper<AiMessage> msgWrapper = new LambdaQueryWrapper<>();
        msgWrapper.eq(AiMessage::getConversationId, conversationId);
        messageMapper.delete(msgWrapper);

        // 删除对话
        this.removeById(conversationId);
    }
}
