package com.fdzcxy.jwc.academic.cms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.cms.dto.CmsDtos;
import com.fdzcxy.jwc.academic.cms.entity.CmsContact;
import com.fdzcxy.jwc.academic.cms.entity.CmsGuide;
import com.fdzcxy.jwc.academic.cms.entity.CmsMessage;
import com.fdzcxy.jwc.academic.cms.entity.CmsNotice;
import com.fdzcxy.jwc.academic.cms.mapper.CmsContactMapper;
import com.fdzcxy.jwc.academic.cms.mapper.CmsGuideMapper;
import com.fdzcxy.jwc.academic.cms.mapper.CmsMessageMapper;
import com.fdzcxy.jwc.academic.cms.mapper.CmsNoticeMapper;
import com.fdzcxy.jwc.academic.cms.mapper.CmsNoticeReadMapper;
import com.fdzcxy.jwc.academic.cms.support.CmsSupport;
import com.fdzcxy.jwc.academic.cms.vo.CmsVos;
import com.fdzcxy.jwc.academic.cms.entity.CmsNoticeRead;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 模块 12 公共信息与个人助理服务。
 *
 * <p>实现要点：</p>
 * <ul>
 *   <li>通知可见性统一由 {@link #visibleNoticeWhere()} 生成，避免列表/详情/未读数三处口径漂移；</li>
 *   <li>通知已读使用唯一键 + INSERT IGNORE 保证幂等；</li>
 *   <li>留言以 root_id 聚合，回复继承根会话，权限只允许参与者或管理员；</li>
 *   <li>富文本统一经 {@link CmsSupport#sanitizeHtml(String)} 处理。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CmsService {

    private final CmsNoticeMapper noticeMapper;
    private final CmsNoticeReadMapper noticeReadMapper;
    private final CmsGuideMapper guideMapper;
    private final CmsContactMapper contactMapper;
    private final CmsMessageMapper messageMapper;
    private final CmsSupport support;
    private final JdbcTemplate jdbc;

    // ==================== 通知：管理端 ====================

    public PageResult<CmsVos.NoticeVO> adminNotices(String keyword, String noticeType,
                                                    String status, int pageNum, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE n.deleted = 0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (n.title LIKE ? OR n.summary LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (noticeType != null && !noticeType.isBlank()) {
            where.append(" AND n.notice_type = ?");
            args.add(noticeType);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND n.status = ?");
            args.add(status);
        }
        String countSql = "SELECT COUNT(*) FROM cms_notice n" + where;
        String dataSql = "SELECT n.*, u.real_name AS publisher_name FROM cms_notice n "
                + "LEFT JOIN sys_user u ON u.id = n.publisher_id" + where
                + " ORDER BY n.top_flag DESC, n.create_time DESC";
        Map<String, Object> page = support.page(countSql, dataSql, args, pageNum, pageSize);
        return page(page, pageNum, pageSize);
    }

    public CmsVos.NoticeVO adminNotice(Long id) {
        Map<String, Object> row = one("SELECT n.*, u.real_name AS publisher_name FROM cms_notice n "
                + "LEFT JOIN sys_user u ON u.id = n.publisher_id WHERE n.id = ? AND n.deleted = 0", id);
        if (row == null) {
            throw new BizException(ErrorCode.CMS_NOTICE_NOT_FOUND);
        }
        return notice(row, true);
    }

    @Transactional
    public Long createNotice(CmsDtos.NoticeSaveDTO dto) {
        validateTarget(dto.getTargetType(), dto.getTargetId());
        CmsNotice notice = new CmsNotice();
        apply(notice, dto);
        notice.setPublisherId(support.userId());
        boolean publish = Boolean.TRUE.equals(dto.getPublishNow());
        notice.setStatus(publish ? "PUBLISHED" : "DRAFT");
        notice.setPublishTime(publish ? LocalDateTime.now() : null);
        noticeMapper.insert(notice);
        return notice.getId();
    }

    @Transactional
    public void updateNotice(Long id, CmsDtos.NoticeSaveDTO dto) {
        CmsNotice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException(ErrorCode.CMS_NOTICE_NOT_FOUND);
        }
        if ("CLOSED".equals(notice.getStatus())) {
            throw new BizException(ErrorCode.CMS_NOTICE_STATUS_INVALID);
        }
        validateTarget(dto.getTargetType(), dto.getTargetId());
        apply(notice, dto);
        if ("PUBLISHED".equals(notice.getStatus())) {
            notice.setPublishTime(LocalDateTime.now());
        }
        noticeMapper.updateById(notice);
    }

    @Transactional
    public void deleteNotice(Long id) {
        CmsNotice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException(ErrorCode.CMS_NOTICE_NOT_FOUND);
        }
        noticeMapper.deleteById(id);
    }

    @Transactional
    public void publishNotice(Long id) {
        CmsNotice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException(ErrorCode.CMS_NOTICE_NOT_FOUND);
        }
        if ("CLOSED".equals(notice.getStatus())) {
            throw new BizException(ErrorCode.CMS_NOTICE_STATUS_INVALID);
        }
        notice.setStatus("PUBLISHED");
        notice.setPublishTime(LocalDateTime.now());
        noticeMapper.updateById(notice);
    }

    @Transactional
    public void closeNotice(Long id) {
        CmsNotice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException(ErrorCode.CMS_NOTICE_NOT_FOUND);
        }
        notice.setStatus("CLOSED");
        noticeMapper.updateById(notice);
    }

    // ==================== 通知：师生端 ====================

    public PageResult<CmsVos.NoticeVO> portalNotices(String noticeType, int pageNum, int pageSize) {
        NoticeWhere visible = visibleNoticeWhere();
        StringBuilder where = new StringBuilder(visible.where());
        List<Object> args = new ArrayList<>(visible.args());
        if (noticeType != null && !noticeType.isBlank()) {
            where.append(" AND n.notice_type = ?");
            args.add(noticeType);
        }
        String countSql = "SELECT COUNT(*) FROM cms_notice n" + where;
        String dataSql = "SELECT n.*, u.real_name AS publisher_name, "
                + "EXISTS(SELECT 1 FROM cms_notice_read r WHERE r.notice_id = n.id AND r.user_id = ? AND r.deleted = 0) AS read_flag, "
                + "(SELECT COUNT(*) FROM cms_notice_read r WHERE r.notice_id = n.id AND r.deleted = 0) AS read_count "
                + "FROM cms_notice n LEFT JOIN sys_user u ON u.id = n.publisher_id" + where
                + " ORDER BY n.top_flag DESC, n.publish_time DESC, n.id DESC";
        // read_flag 的子查询参数位于 SELECT 中，必须放在 WHERE 参数之前
        List<Object> dataArgs = new ArrayList<>();
        dataArgs.add(support.userId());
        dataArgs.addAll(args);
        String countSqlFinal = countSql;
        Long total = jdbc.queryForObject(countSqlFinal, Long.class, args.toArray());
        List<Object> queryArgs = new ArrayList<>(dataArgs);
        queryArgs.add(pageSize);
        queryArgs.add((long) (pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(dataSql + " LIMIT ? OFFSET ?", queryArgs.toArray());
        List<CmsVos.NoticeVO> records = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            records.add(notice(support.camel(row), false));
        }
        return PageResult.of(records, total == null ? 0 : total, pageNum, pageSize);
    }

    public List<CmsVos.NoticeVO> importantNotices() {
        NoticeWhere visible = visibleNoticeWhere();
        String sql = "SELECT n.*, u.real_name AS publisher_name, "
                + "EXISTS(SELECT 1 FROM cms_notice_read r WHERE r.notice_id = n.id AND r.user_id = ? AND r.deleted = 0) AS read_flag, "
                + "(SELECT COUNT(*) FROM cms_notice_read r WHERE r.notice_id = n.id AND r.deleted = 0) AS read_count "
                + "FROM cms_notice n LEFT JOIN sys_user u ON u.id = n.publisher_id"
                + visible.where() + " AND (n.notice_type = 'IMPORTANT' OR n.top_flag = 1) "
                + "ORDER BY n.top_flag DESC, n.publish_time DESC, n.id DESC LIMIT 20";
        List<Object> args = new ArrayList<>();
        args.add(support.userId());
        args.addAll(visible.args());
        List<CmsVos.NoticeVO> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, args.toArray())) {
            out.add(notice(support.camel(row), false));
        }
        return out;
    }

    @Transactional
    public CmsVos.NoticeVO portalNotice(Long id) {
        NoticeWhere visible = visibleNoticeWhere();
        List<Object> args = new ArrayList<>(visible.args());
        args.add(id);
        String sql = "SELECT n.*, u.real_name AS publisher_name, "
                + "(SELECT COUNT(*) FROM cms_notice_read r WHERE r.notice_id = n.id AND r.deleted = 0) AS read_count "
                + "FROM cms_notice n LEFT JOIN sys_user u ON u.id = n.publisher_id"
                + visible.where() + " AND n.id = ?";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args.toArray());
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.CMS_NOTICE_NOT_FOUND);
        }
        CmsNoticeRead read = new CmsNoticeRead();
        read.setNoticeId(id);
        read.setUserId(support.userId());
        read.setReadTime(LocalDateTime.now());
        try {
            noticeReadMapper.insert(read);
        } catch (Exception ignored) {
            // 唯一键冲突表示已读过，幂等
        }
        Map<String, Object> row = support.camel(rows.get(0));
        row.put("readFlag", true);
        return notice(row, true);
    }

    public long unreadCount() {
        NoticeWhere visible = visibleNoticeWhere();
        String sql = "SELECT COUNT(*) FROM cms_notice n" + visible.where()
                + " AND NOT EXISTS(SELECT 1 FROM cms_notice_read r WHERE r.notice_id = n.id "
                + "AND r.user_id = ? AND r.deleted = 0)";
        List<Object> args = new ArrayList<>(visible.args());
        args.add(support.userId());
        Long count = jdbc.queryForObject(sql, Long.class, args.toArray());
        return count == null ? 0 : count;
    }

    // ==================== 办事指南 ====================

    public PageResult<CmsVos.GuideVO> adminGuides(String keyword, String category, int pageNum, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE g.deleted = 0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (g.title LIKE ? OR g.content LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (category != null && !category.isBlank()) {
            where.append(" AND g.category = ?");
            args.add(category);
        }
        String countSql = "SELECT COUNT(*) FROM cms_guide g" + where;
        String dataSql = "SELECT g.*, u.real_name AS publisher_name FROM cms_guide g "
                + "LEFT JOIN sys_user u ON u.id = g.publisher_id" + where
                + " ORDER BY g.sort_no ASC, g.id DESC";
        return guidePage(support.page(countSql, dataSql, args, pageNum, pageSize), pageNum, pageSize);
    }

    public CmsVos.GuideVO adminGuide(Long id) {
        Map<String, Object> row = one("SELECT g.*, u.real_name AS publisher_name FROM cms_guide g "
                + "LEFT JOIN sys_user u ON u.id = g.publisher_id WHERE g.id = ? AND g.deleted = 0", id);
        if (row == null) {
            throw new BizException(ErrorCode.CMS_GUIDE_NOT_FOUND);
        }
        return guide(support.camel(row));
    }

    @Transactional
    public Long createGuide(CmsDtos.GuideSaveDTO dto) {
        CmsGuide guide = new CmsGuide();
        apply(guide, dto);
        guide.setPublisherId(support.userId());
        guide.setPublishTime(LocalDateTime.now());
        guideMapper.insert(guide);
        return guide.getId();
    }

    @Transactional
    public void updateGuide(Long id, CmsDtos.GuideSaveDTO dto) {
        CmsGuide guide = guideMapper.selectById(id);
        if (guide == null) {
            throw new BizException(ErrorCode.CMS_GUIDE_NOT_FOUND);
        }
        apply(guide, dto);
        guideMapper.updateById(guide);
    }

    @Transactional
    public void deleteGuide(Long id) {
        if (guideMapper.selectById(id) == null) {
            throw new BizException(ErrorCode.CMS_GUIDE_NOT_FOUND);
        }
        guideMapper.deleteById(id);
    }

    public List<CmsVos.GuideVO> portalGuides(String category, String keyword) {
        StringBuilder where = new StringBuilder(" WHERE g.deleted = 0 AND g.status = 1");
        List<Object> args = new ArrayList<>();
        if (category != null && !category.isBlank()) {
            where.append(" AND g.category = ?");
            args.add(category);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (g.title LIKE ? OR g.content LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT g.*, u.real_name AS publisher_name FROM cms_guide g "
                        + "LEFT JOIN sys_user u ON u.id = g.publisher_id" + where
                        + " ORDER BY g.sort_no ASC, g.id DESC", args.toArray());
        List<CmsVos.GuideVO> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            out.add(guide(support.camel(row)));
        }
        return out;
    }

    public CmsVos.GuideVO portalGuide(Long id) {
        Map<String, Object> row = one("SELECT g.*, u.real_name AS publisher_name FROM cms_guide g "
                + "LEFT JOIN sys_user u ON u.id = g.publisher_id "
                + "WHERE g.id = ? AND g.deleted = 0 AND g.status = 1", id);
        if (row == null) {
            throw new BizException(ErrorCode.CMS_GUIDE_NOT_FOUND);
        }
        return guide(support.camel(row));
    }

    // ==================== 联系方式 ====================

    public PageResult<CmsVos.ContactVO> adminContacts(String keyword, Long deptId,
                                                      int pageNum, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE c.deleted = 0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (c.contact_name LIKE ? OR c.duty LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (deptId != null) {
            where.append(" AND c.dept_id = ?");
            args.add(deptId);
        }
        String countSql = "SELECT COUNT(*) FROM cms_contact c" + where;
        String dataSql = "SELECT c.*, d.dept_name FROM cms_contact c "
                + "LEFT JOIN sys_dept d ON d.id = c.dept_id" + where
                + " ORDER BY d.sort_no ASC, c.sort_no ASC, c.id ASC";
        return contactPage(support.page(countSql, dataSql, args, pageNum, pageSize), pageNum, pageSize);
    }

    @Transactional
    public Long createContact(CmsDtos.ContactSaveDTO dto) {
        CmsContact contact = new CmsContact();
        apply(contact, dto);
        contactMapper.insert(contact);
        return contact.getId();
    }

    @Transactional
    public void updateContact(Long id, CmsDtos.ContactSaveDTO dto) {
        CmsContact contact = contactMapper.selectById(id);
        if (contact == null) {
            throw new BizException(ErrorCode.CMS_CONTACT_NOT_FOUND);
        }
        apply(contact, dto);
        contactMapper.updateById(contact);
    }

    @Transactional
    public void deleteContact(Long id) {
        if (contactMapper.selectById(id) == null) {
            throw new BizException(ErrorCode.CMS_CONTACT_NOT_FOUND);
        }
        contactMapper.deleteById(id);
    }

    public List<CmsVos.ContactVO> portalContacts(Long deptId) {
        StringBuilder where = new StringBuilder(" WHERE c.deleted = 0 AND c.status = 1");
        List<Object> args = new ArrayList<>();
        if (deptId != null) {
            where.append(" AND c.dept_id = ?");
            args.add(deptId);
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT c.*, d.dept_name FROM cms_contact c "
                        + "LEFT JOIN sys_dept d ON d.id = c.dept_id" + where
                        + " ORDER BY d.sort_no ASC, c.sort_no ASC, c.id ASC", args.toArray());
        List<CmsVos.ContactVO> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            out.add(contact(support.camel(row)));
        }
        return out;
    }

    // ==================== 留言 ====================

    public List<CmsVos.ResponderVO> responders() {
        String sql = "SELECT u.id AS user_id, u.username, u.real_name, u.user_type, "
                + "GROUP_CONCAT(DISTINCT r.role_name) AS role_names, d.dept_name "
                + "FROM sys_user u "
                + "JOIN sys_user_role ur ON ur.user_id = u.id "
                + "JOIN sys_role r ON r.id = ur.role_id "
                + "LEFT JOIN sys_dept d ON d.id = u.dept_id "
                + "WHERE u.deleted = 0 AND u.status = 1 AND u.id <> ? "
                + "AND r.role_code IN ('ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER') "
                + "GROUP BY u.id, u.username, u.real_name, u.user_type, d.dept_name "
                + "ORDER BY FIELD(MAX(r.role_code),'ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER'), u.real_name "
                + "LIMIT 100";
        List<CmsVos.ResponderVO> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, support.userId())) {
            Map<String, Object> m = support.camel(row);
            CmsVos.ResponderVO vo = new CmsVos.ResponderVO();
            vo.setUserId(support.asLong(m.get("userId")));
            vo.setUsername(support.str(m, "username"));
            vo.setRealName(support.str(m, "realName"));
            vo.setUserType(support.str(m, "userType"));
            vo.setRoleNames(support.str(m, "roleNames"));
            vo.setDeptName(support.str(m, "deptName"));
            out.add(vo);
        }
        return out;
    }

    public PageResult<Map<String, Object>> myMessages(String status, int pageNum, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE m.deleted = 0 AND m.root_id = 0 "
                + "AND (m.sender_id = ? OR m.receiver_id = ?)");
        List<Object> args = new ArrayList<>();
        args.add(support.userId());
        args.add(support.userId());
        if (status != null && !status.isBlank()) {
            where.append(" AND m.status = ?");
            args.add(status);
        }
        String countSql = "SELECT COUNT(*) FROM cms_message m" + where;
        String dataSql = messageListSql() + where + " ORDER BY m.create_time DESC";
        Map<String, Object> page = support.page(countSql, dataSql, args, pageNum, pageSize);
        return PageResult.of(support.camelList(records(page)), count(page), pageNum, pageSize);
    }

    public PageResult<Map<String, Object>> adminMessages(String keyword, String status,
                                                         Integer isRead, int pageNum, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE m.deleted = 0 AND m.root_id = 0");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (m.title LIKE ? OR m.content LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND m.status = ?");
            args.add(status);
        }
        if (isRead != null) {
            where.append(" AND m.is_read = ?");
            args.add(isRead);
        }
        String countSql = "SELECT COUNT(*) FROM cms_message m" + where;
        String dataSql = messageListSql() + where + " ORDER BY m.create_time DESC";
        Map<String, Object> page = support.page(countSql, dataSql, args, pageNum, pageSize);
        return PageResult.of(support.camelList(records(page)), count(page), pageNum, pageSize);
    }

    public CmsVos.MessageThreadVO thread(Long rootId, boolean adminMode) {
        Map<String, Object> rootRow = one("SELECT m.*, su.real_name AS sender_name, ru.real_name AS receiver_name "
                + "FROM cms_message m LEFT JOIN sys_user su ON su.id = m.sender_id "
                + "LEFT JOIN sys_user ru ON ru.id = m.receiver_id "
                + "WHERE m.id = ? AND m.deleted = 0", rootId);
        if (rootRow == null) {
            throw new BizException(ErrorCode.CMS_MESSAGE_NOT_FOUND);
        }
        CmsMessage root = messageMapper.selectById(rootId);
        if (root == null) {
            throw new BizException(ErrorCode.CMS_MESSAGE_NOT_FOUND);
        }
        Long me = support.userId();
        boolean participant = me.equals(root.getSenderId()) || me.equals(root.getReceiverId());
        if (!adminMode && !participant) {
            throw new BizException(ErrorCode.CMS_MESSAGE_FORBIDDEN);
        }
        jdbc.update("UPDATE cms_message SET is_read = 1, read_time = NOW() "
                + "WHERE root_id = ? AND receiver_id = ? AND is_read = 0 AND deleted = 0", rootId, me);
        if (me.equals(root.getReceiverId())) {
            jdbc.update("UPDATE cms_message SET is_read = 1, read_time = NOW() WHERE id = ? AND is_read = 0", rootId);
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT m.*, su.real_name AS sender_name, ru.real_name AS receiver_name "
                        + "FROM cms_message m LEFT JOIN sys_user su ON su.id = m.sender_id "
                        + "LEFT JOIN sys_user ru ON ru.id = m.receiver_id "
                        + "WHERE m.deleted = 0 AND (m.id = ? OR m.root_id = ?) ORDER BY m.create_time ASC",
                rootId, rootId);
        CmsVos.MessageThreadVO vo = new CmsVos.MessageThreadVO();
        vo.setRoot(message(support.camel(rows.get(0))));
        for (int i = 1; i < rows.size(); i++) {
            vo.getReplies().add(message(support.camel(rows.get(i))));
        }
        vo.setStatus(root.getStatus());
        vo.setCounterpartName(me.equals(root.getSenderId()) ? rootRow.get("receiver_name") == null ? null
                : String.valueOf(rootRow.get("receiver_name")) : rootRow.get("sender_name") == null ? null
                : String.valueOf(rootRow.get("sender_name")));
        return vo;
    }

    @Transactional
    public Long createMessage(CmsDtos.MessageCreateDTO dto) {
        if (dto.getReceiverId() == null) {
            throw new BizException(ErrorCode.CMS_MESSAGE_RECEIVER_INVALID);
        }
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user u JOIN sys_user_role ur ON ur.user_id = u.id "
                + "JOIN sys_role r ON r.id = ur.role_id WHERE u.id = ? AND u.deleted = 0 AND u.status = 1 "
                + "AND r.role_code IN ('ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER')", Long.class, dto.getReceiverId());
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.CMS_MESSAGE_RECEIVER_INVALID);
        }
        CmsMessage message = new CmsMessage();
        message.setRootId(0L);
        message.setParentId(0L);
        message.setSenderId(support.userId());
        message.setReceiverId(dto.getReceiverId());
        message.setTitle(dto.getTitle().trim());
        message.setContent(dto.getContent().trim());
        message.setMessageType("QUESTION");
        message.setIsRead(0);
        message.setStatus("NORMAL");
        messageMapper.insert(message);
        return message.getId();
    }

    @Transactional
    public Long replyMessage(Long rootId, CmsDtos.MessageReplyDTO dto) {
        CmsMessage root = messageMapper.selectById(rootId);
        if (root == null || !Long.valueOf(0L).equals(root.getRootId())) {
            throw new BizException(ErrorCode.CMS_MESSAGE_NOT_FOUND);
        }
        Long me = support.userId();
        boolean participant = me.equals(root.getSenderId()) || me.equals(root.getReceiverId());
        if (!support.isAdmin() && !participant) {
            throw new BizException(ErrorCode.CMS_MESSAGE_FORBIDDEN);
        }
        if ("CLOSED".equals(root.getStatus())) {
            throw new BizException(ErrorCode.CMS_MESSAGE_CLOSED);
        }
        Long receiver;
        if (me.equals(root.getSenderId())) {
            receiver = root.getReceiverId();
        } else if (me.equals(root.getReceiverId())) {
            receiver = root.getSenderId();
        } else {
            receiver = root.getSenderId();
        }
        CmsMessage reply = new CmsMessage();
        reply.setRootId(rootId);
        reply.setParentId(rootId);
        reply.setSenderId(me);
        reply.setReceiverId(receiver);
        reply.setContent(dto.getContent().trim());
        reply.setMessageType("REPLY");
        reply.setIsRead(0);
        reply.setStatus("NORMAL");
        messageMapper.insert(reply);
        return reply.getId();
    }

    @Transactional
    public void closeMessage(Long rootId) {
        CmsMessage root = messageMapper.selectById(rootId);
        if (root == null) {
            throw new BizException(ErrorCode.CMS_MESSAGE_NOT_FOUND);
        }
        if (!support.isAdmin() && !support.userId().equals(root.getSenderId())) {
            throw new BizException(ErrorCode.CMS_MESSAGE_FORBIDDEN);
        }
        root.setStatus("CLOSED");
        messageMapper.updateById(root);
    }

    // ==================== 内部工具 ====================

    private String messageListSql() {
        return "SELECT m.id, m.root_id, m.parent_id, m.sender_id, su.real_name AS sender_name, "
                + "m.receiver_id, ru.real_name AS receiver_name, m.title, m.content, m.message_type, "
                + "m.is_read, m.status, m.create_time, "
                + "(SELECT COUNT(*) FROM cms_message r WHERE r.deleted = 0 AND r.root_id = m.id) AS reply_count, "
                + "(SELECT COUNT(*) FROM cms_message r WHERE r.deleted = 0 AND r.root_id = m.id "
                + "AND r.receiver_id = " + support.userId() + " AND r.is_read = 0) AS unread_count "
                + "FROM cms_message m LEFT JOIN sys_user su ON su.id = m.sender_id "
                + "LEFT JOIN sys_user ru ON ru.id = m.receiver_id";
    }

    private NoticeWhere visibleNoticeWhere() {
        String where = " WHERE n.deleted = 0 AND n.status = 'PUBLISHED' "
                + "AND (n.publish_time IS NULL OR n.publish_time <= NOW()) "
                + "AND (n.expire_time IS NULL OR n.expire_time > NOW()) "
                + "AND (n.target_type = 'ALL' "
                + "OR (n.target_type = 'DEPT' AND n.target_id = ?) "
                + "OR (n.target_type = 'USER' AND n.target_id = ?) "
                + "OR (n.target_type = 'ROLE' AND n.target_id IN (SELECT role_id FROM sys_user_role WHERE user_id = ?)))";
        List<Object> args = new ArrayList<>();
        Long deptId = support.deptId();
        args.add(deptId == null ? -1L : deptId);
        args.add(support.userId());
        args.add(support.userId());
        return new NoticeWhere(where, args);
    }

    private record NoticeWhere(String where, List<Object> args) {
    }

    private void validateTarget(String targetType, Long targetId) {
        if (targetType == null || targetType.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST);
        }
        if (!"ALL".equals(targetType) && targetId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST);
        }
    }

    private void apply(CmsNotice notice, CmsDtos.NoticeSaveDTO dto) {
        notice.setTitle(dto.getTitle().trim());
        notice.setNoticeType(dto.getNoticeType() == null ? "NORMAL" : dto.getNoticeType());
        notice.setSummary(dto.getSummary());
        notice.setContent(support.sanitizeHtml(dto.getContent()));
        notice.setTargetType(dto.getTargetType() == null ? "ALL" : dto.getTargetType());
        notice.setTargetId("ALL".equals(dto.getTargetType()) ? null : dto.getTargetId());
        notice.setTopFlag(dto.getTopFlag() == null ? 0 : dto.getTopFlag());
        notice.setExpireTime(dto.getExpireTime());
        notice.setRemark(dto.getRemark());
    }

    private void apply(CmsGuide guide, CmsDtos.GuideSaveDTO dto) {
        guide.setTitle(dto.getTitle().trim());
        guide.setCategory(dto.getCategory());
        guide.setContent(support.sanitizeHtml(dto.getContent()));
        guide.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        guide.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        guide.setRemark(dto.getRemark());
    }

    private void apply(CmsContact contact, CmsDtos.ContactSaveDTO dto) {
        contact.setDeptId(dto.getDeptId());
        contact.setContactName(dto.getContactName().trim());
        contact.setDuty(dto.getDuty());
        contact.setPhone(dto.getPhone());
        contact.setOfficeRoom(dto.getOfficeRoom());
        contact.setEmail(dto.getEmail());
        contact.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        contact.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        contact.setRemark(dto.getRemark());
    }

    private Map<String, Object> one(String sql, Object... args) {
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private CmsVos.NoticeVO notice(Map<String, Object> m, boolean withContent) {
        CmsVos.NoticeVO vo = new CmsVos.NoticeVO();
        vo.setId(support.asLong(m.get("id")));
        vo.setTitle(support.str(m, "title"));
        vo.setNoticeType(support.str(m, "noticeType"));
        vo.setSummary(support.str(m, "summary"));
        if (withContent) {
            vo.setContent(support.str(m, "content"));
        }
        vo.setPublisherId(support.asLong(m.get("publisherId")));
        vo.setPublisherName(support.str(m, "publisherName"));
        vo.setPublishTime(support.asDateTime(m.get("publishTime")));
        vo.setExpireTime(support.asDateTime(m.get("expireTime")));
        vo.setTargetType(support.str(m, "targetType"));
        vo.setTargetId(support.asLong(m.get("targetId")));
        vo.setTopFlag(support.asInt(m.get("topFlag")));
        vo.setStatus(support.str(m, "status"));
        vo.setAttachmentFileId(support.asLong(m.get("attachmentFileId")));
        vo.setRemark(support.str(m, "remark"));
        Object readFlag = m.get("readFlag");
        vo.setReadFlag(readFlag == null ? null
                : Boolean.TRUE.equals(readFlag) || support.asInt(readFlag) == 1);
        vo.setReadCount(support.asLong(m.get("readCount")));
        return vo;
    }

    private CmsVos.GuideVO guide(Map<String, Object> m) {
        CmsVos.GuideVO vo = new CmsVos.GuideVO();
        vo.setId(support.asLong(m.get("id")));
        vo.setTitle(support.str(m, "title"));
        vo.setCategory(support.str(m, "category"));
        vo.setContent(support.str(m, "content"));
        vo.setSortNo(support.asInt(m.get("sortNo")));
        vo.setStatus(support.asInt(m.get("status")));
        vo.setPublisherId(support.asLong(m.get("publisherId")));
        vo.setPublisherName(support.str(m, "publisherName"));
        vo.setPublishTime(support.asDateTime(m.get("publishTime")));
        vo.setRemark(support.str(m, "remark"));
        return vo;
    }

    private CmsVos.ContactVO contact(Map<String, Object> m) {
        CmsVos.ContactVO vo = new CmsVos.ContactVO();
        vo.setId(support.asLong(m.get("id")));
        vo.setDeptId(support.asLong(m.get("deptId")));
        vo.setDeptName(support.str(m, "deptName"));
        vo.setContactName(support.str(m, "contactName"));
        vo.setDuty(support.str(m, "duty"));
        vo.setPhone(support.str(m, "phone"));
        vo.setOfficeRoom(support.str(m, "officeRoom"));
        vo.setEmail(support.str(m, "email"));
        vo.setSortNo(support.asInt(m.get("sortNo")));
        vo.setStatus(support.asInt(m.get("status")));
        vo.setRemark(support.str(m, "remark"));
        return vo;
    }

    private CmsVos.MessageVO message(Map<String, Object> m) {
        CmsVos.MessageVO vo = new CmsVos.MessageVO();
        vo.setId(support.asLong(m.get("id")));
        vo.setRootId(support.asLong(m.get("rootId")));
        vo.setParentId(support.asLong(m.get("parentId")));
        vo.setSenderId(support.asLong(m.get("senderId")));
        vo.setSenderName(support.str(m, "senderName"));
        vo.setReceiverId(support.asLong(m.get("receiverId")));
        vo.setReceiverName(support.str(m, "receiverName"));
        vo.setTitle(support.str(m, "title"));
        vo.setContent(support.str(m, "content"));
        vo.setMessageType(support.str(m, "messageType"));
        vo.setIsRead(support.asInt(m.get("isRead")));
        vo.setStatus(support.str(m, "status"));
        vo.setCreateTime(support.asDateTime(m.get("createTime")));
        return vo;
    }

    private PageResult<CmsVos.NoticeVO> page(Map<String, Object> page, int pageNum, int pageSize) {
        List<CmsVos.NoticeVO> records = new ArrayList<>();
        for (Map<String, Object> row : records(page)) {
            records.add(notice(support.camel(row), false));
        }
        return PageResult.of(records, count(page), pageNum, pageSize);
    }

    private PageResult<CmsVos.GuideVO> guidePage(Map<String, Object> page, int pageNum, int pageSize) {
        List<CmsVos.GuideVO> records = new ArrayList<>();
        for (Map<String, Object> row : records(page)) {
            records.add(guide(support.camel(row)));
        }
        return PageResult.of(records, count(page), pageNum, pageSize);
    }

    private PageResult<CmsVos.ContactVO> contactPage(Map<String, Object> page, int pageNum, int pageSize) {
        List<CmsVos.ContactVO> records = new ArrayList<>();
        for (Map<String, Object> row : records(page)) {
            records.add(contact(support.camel(row)));
        }
        return PageResult.of(records, count(page), pageNum, pageSize);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> records(Map<String, Object> page) {
        Object v = page.get("records");
        return v == null ? List.of() : (List<Map<String, Object>>) v;
    }

    private long count(Map<String, Object> page) {
        Object v = page.get("total");
        return v instanceof Number n ? n.longValue() : 0L;
    }
}