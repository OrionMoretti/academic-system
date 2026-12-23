package com.fdzcxy.jwc.academic.application.support;

import com.fdzcxy.jwc.academic.grade.service.TranscriptPdfService;
import com.fdzcxy.jwc.academic.support.PdfFontSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 证明文件 PDF 生成：在读证明、成绩单、学籍证明。
 *
 * <p>成绩单复用模块 5 的 TranscriptPdfService，保证成绩口径一致；另外两种证明使用
 * 简单固定模板。字体路径与模块 5 共用 jwc.pdf.font-path。</p>
 */
@Service
public class CertificatePdfService {

    private final JdbcTemplate jdbc;
    private final TranscriptPdfService transcriptPdfService;

    @Value("${jwc.pdf.font-path:C:/Windows/Fonts/simhei.ttf}")
    private String fontPath;

    public CertificatePdfService(JdbcTemplate jdbc, TranscriptPdfService transcriptPdfService) {
        this.jdbc = jdbc;
        this.transcriptPdfService = transcriptPdfService;
    }

    public byte[] generate(Long applyId) {
        Map<String, Object> apply = jdbc.queryForMap("""
                SELECT a.certificate_type, a.student_id, a.language, a.purpose, a.copies,
                       s.student_no, s.student_name, s.gender, s.id_card_no, s.grade_year,
                       m.major_name, c.class_name, d.dept_name
                FROM app_certificate_print a
                JOIN base_student s ON s.id = a.student_id AND s.deleted = 0
                JOIN base_major m ON m.id = s.major_id AND m.deleted = 0
                LEFT JOIN base_class c ON c.id = s.class_id AND c.deleted = 0
                LEFT JOIN base_major_direction dir ON dir.id = s.direction_id AND dir.deleted = 0
                LEFT JOIN sys_dept d ON d.id = m.dept_id AND d.deleted = 0
                WHERE a.id = ? AND a.deleted = 0
                """, applyId);
        String type = String.valueOf(apply.get("certificate_type"));
        if ("TRANSCRIPT".equalsIgnoreCase(type)) {
            return transcriptPdfService.transcript(WorkflowSupport.asLong(apply.get("student_id")));
        }
        String title = switch (type == null ? "" : type.toUpperCase()) {
            case "ENROLLMENT" -> "在读证明";
            case "STUDENT_STATUS" -> "学籍证明";
            default -> "证明";
        };
        return simpleCertificate(title, apply);
    }

    private byte[] simpleCertificate(String title, Map<String, Object> s) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // 优先读取 jwc.pdf.font-path；Windows 开发机与 Linux 部署机按候选路径自动回退
            File fontFile = PdfFontSupport.resolve(fontPath);
            PDType0Font font = PDType0Font.load(doc, fontFile);
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                float y = 760;
                y = text(cs, font, 22, 180, y, title);
                y = text(cs, font, 12, 70, y - 50,
                        "兹证明 " + str(s.get("student_name")) + "（学号：" + str(s.get("student_no")) + "）");
                y = text(cs, font, 12, 70, y - 28,
                        "系我院 " + str(s.get("dept_name")) + " " + str(s.get("major_name"))
                                + " 专业 " + str(s.get("grade_year")) + " 级学生。");
                y = text(cs, font, 12, 70, y - 28,
                        "班级：" + str(s.get("class_name")) + "    性别：" + genderText(s.get("gender")));
                y = text(cs, font, 12, 70, y - 28,
                        "身份证号：" + WorkflowSupport.mask(str(s.get("id_card_no"))));
                y = text(cs, font, 12, 70, y - 28,
                        "用途：" + (s.get("purpose") == null ? "学生本人申请" : str(s.get("purpose"))));
                y = text(cs, font, 12, 70, y - 70, "福州大学至诚学院  教务处");
                y = text(cs, font, 12, 70, y - 28,
                        "出具日期：" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy年MM月dd日")));
                y = text(cs, font, 9, 70, y - 60, "本证明由教务管理系统生成，可通过系统验真。");
            }
            doc.save(out);
            return out.toByteArray();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.CERTIFICATE_GENERATE_FAILED, "证明文件生成失败：" + e.getMessage());
        }
    }

    private float text(PDPageContentStream cs, PDType0Font font, float size, float x, float y, String text)
            throws Exception {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(text == null ? "" : text);
        cs.endText();
        return y;
    }

    /**
     * 数据库存储的性别代码转中文：1=男、2=女；兼容 M/F 与中文原值。
     */
    private String genderText(Object value) {
        String raw = str(value).trim();
        return switch (raw.toUpperCase()) {
            case "1", "M", "MALE", "男" -> "男";
            case "2", "F", "FEMALE", "女" -> "女";
            default -> raw;
        };
    }

    private String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}