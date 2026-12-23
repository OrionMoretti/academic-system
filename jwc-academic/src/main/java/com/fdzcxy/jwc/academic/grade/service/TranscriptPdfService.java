package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.academic.support.PdfFontSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 学生成绩单 PDF。使用 PDFBox 3，中文字体路径可通过 jwc.pdf.font-path 配置。
 */
@Service
@RequiredArgsConstructor
public class TranscriptPdfService {

    private final GradeSupport support;
    private final GradeQueryService queryService;

    @Value("${jwc.pdf.font-path:C:/Windows/Fonts/simhei.ttf}")
    private String fontPath;

    public byte[] transcript(Long studentId) {
        // 优先读取 jwc.pdf.font-path；Windows 开发机与 Linux 部署机按候选路径自动回退
        File fontFile;
        try {
            fontFile = PdfFontSupport.resolve(fontPath);
        } catch (java.io.IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "成绩单中文字体不存在：" + e.getMessage());
        }
        Map<String, Object> data = queryService.transcript(studentId);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType0Font font = PDType0Font.load(doc, fontFile);
            PDPage page = new PDPage();
            doc.addPage(page);
            PDPageContentStream cs = new PDPageContentStream(doc, page);
            float y = 800;
            y = text(cs, font, 18, 50, y, "福州大学至诚学院学生成绩单");
            Map<String, Object> stu = cast(data.get("student"));
            y = text(cs, font, 10, 50, y - 10,
                    "姓名：" + str(stu.get("student_name")) + "    学号：" + str(stu.get("student_no"))
                            + "    专业：" + str(stu.get("major_name")) + "    班级：" + str(stu.get("class_name")));
            y = text(cs, font, 9, 50, y - 4, "打印时间："
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            y -= 12;
            y = text(cs, font, 9, 50, y,
                    "学期        课程号        课程名称                 学分   成绩    绩点   备注");
            y = text(cs, font, 8, 50, y - 3,
                    "--------------------------------------------------------------------------------------");
            List<Map<String, Object>> terms = castList(data.get("terms"));
            for (Map<String, Object> term : terms) {
                for (Map<String, Object> g : castList(term.get("courses"))) {
                    if (y < 70) {
                        cs.close();
                        page = new PDPage();
                        doc.addPage(page);
                        cs = new PDPageContentStream(doc, page);
                        y = 800;
                    }
                    String line = pad(str(term.get("termName")), 10)
                            + pad(str(g.get("courseCode")), 12)
                            + pad(str(g.get("courseName")), 22)
                            + pad(str(g.get("credit")), 6)
                            + pad(scoreText(g), 8)
                            + pad(str(g.get("gradePoint")), 6)
                            + str(g.get("archiveRemark"));
                    y = text(cs, font, 8, 50, y - 12, line);
                }
            }
            y -= 14;
            y = text(cs, font, 10, 50, y, "累计学分：" + str(data.get("totalCredits"))
                    + "    累计 GPA：" + str(data.get("cumulativeGpa")));
            y = text(cs, font, 8, 50, y - 14, "说明：本成绩单由教务管理系统生成，补考/重修/刷分记录按有效成绩显示。");
            cs.close();
            doc.save(out);
            return out.toByteArray();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "成绩单生成失败：" + e.getMessage());
        }
    }

    private String scoreText(Map<String, Object> g) {
        Object level = g.get("levelResult");
        if (level != null && !String.valueOf(level).isBlank()) {
            return switch (String.valueOf(level)) {
                case "EXCELLENT" -> "优秀";
                case "GOOD" -> "良好";
                case "MEDIUM" -> "中等";
                case "PASS" -> "及格";
                case "FAIL" -> "不及格";
                case "QUALIFIED" -> "合格";
                case "UNQUALIFIED" -> "不合格";
                default -> String.valueOf(level);
            };
        }
        Object score = g.get("archiveScore");
        return score == null ? str(g.get("totalScore")) : str(score);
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

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private String pad(String s, int len) {
        StringBuilder b = new StringBuilder(s == null ? "" : s);
        while (b.length() < len) {
            b.append(' ');
        }
        if (b.length() > len) {
            return b.substring(0, len);
        }
        return b.toString();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> cast(Object o) {
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castList(Object o) {
        return (List<Map<String, Object>>) o;
    }
}