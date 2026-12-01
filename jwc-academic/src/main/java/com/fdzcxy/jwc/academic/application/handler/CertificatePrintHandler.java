package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.dto.ApplicationDtos.CertificatePrintDTO;
import com.fdzcxy.jwc.academic.application.entity.AppCertificatePrint;
import com.fdzcxy.jwc.academic.application.mapper.AppCertificatePrintMapper;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.CertificatePdfService;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/** 证明打印申请：审批通过后生成 PDF 并登记 sys_file。 */
@Component
public class CertificatePrintHandler extends AbstractApplicationHandler<AppCertificatePrint> {

    private final AppCertificatePrintMapper mapper;
    private final CertificatePdfService pdfService;

    @Value("${jwc.file.upload-dir:uploads}")
    private String uploadDir;

    public CertificatePrintHandler(WorkflowSupport support, JdbcTemplate jdbc, ObjectMapper objectMapper,
                                   BankCrypto bankCrypto, AppCertificatePrintMapper mapper,
                                   CertificatePdfService pdfService) {
        super(support, jdbc, objectMapper, bankCrypto);
        this.mapper = mapper;
        this.pdfService = pdfService;
    }

    @Override
    public String type() {
        return "CERTIFICATE_PRINT";
    }

    @Override
    public String displayName() {
        return "证明打印申请";
    }

    @Override
    public String tableName() {
        return "app_certificate_print";
    }

    @Override
    public Class<?> dtoClass() {
        return CertificatePrintDTO.class;
    }

    @Override
    public AppCertificatePrint newForm() {
        return new AppCertificatePrint();
    }

    @Override
    protected BaseMapper<AppCertificatePrint> mapper() {
        return mapper;
    }

    @Override
    public void fill(AppCertificatePrint form, Object dto, Map<String, Object> student) {
        CertificatePrintDTO input = (CertificatePrintDTO) dto;
        if (input.getCertificateType() == null || input.getCertificateType().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "证明类型不能为空");
        }
        form.setCertificateType(input.getCertificateType());
        form.setLanguage(input.getLanguage() == null ? "ZH" : input.getLanguage());
        form.setCopies(input.getCopies() == null ? 1 : input.getCopies());
        form.setPurpose(input.getPurpose());
        form.setDeliveryMode(input.getDeliveryMode() == null ? "SELF_PICKUP" : input.getDeliveryMode());
        form.setRecipientAddress(input.getRecipientAddress());
    }

    @Override
    public void onApproved(AppCertificatePrint form) {
        try {
            byte[] bytes = pdfService.generate(form.getId());
            String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
            String fileName = UUID.randomUUID().toString().replace("-", "") + ".pdf";
            String relative = dateDir + "/" + fileName;
            Path target = Path.of(uploadDir, relative);
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);

            KeyHolder keyHolder = new GeneratedKeyHolder();
            Long studentId = form.getStudentId();
            String original = "证明-" + form.getApplyNo() + ".pdf";
            jdbc.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO sys_file(file_name,original_name,file_path,file_url,file_size,content_type,"
                                + "storage_type,biz_type,biz_id,uploader_id,upload_time) "
                                + "VALUES(?,?,?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, fileName);
                ps.setString(2, original);
                ps.setString(3, relative);
                ps.setString(4, "/api/applications/certificates/" + form.getId() + "/download");
                ps.setLong(5, bytes.length);
                ps.setString(6, "application/pdf");
                ps.setString(7, "LOCAL");
                ps.setString(8, "CERTIFICATE");
                ps.setLong(9, form.getId());
                ps.setLong(10, support.userId() == null ? studentId : support.userId());
                ps.setObject(11, LocalDateTime.now());
                return ps;
            }, keyHolder);
            Long fileId = keyHolder.getKey() == null ? null : keyHolder.getKey().longValue();
            jdbc.update("UPDATE app_certificate_print SET file_id=?,status='COMPLETED',finish_time=? WHERE id=?",
                    fileId, LocalDateTime.now(), form.getId());
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.CERTIFICATE_GENERATE_FAILED, "证明文件生成失败：" + e.getMessage());
        }
    }
}