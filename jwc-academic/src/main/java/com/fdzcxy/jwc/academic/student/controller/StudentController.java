package com.fdzcxy.jwc.academic.student.controller;

import com.fdzcxy.jwc.academic.student.dto.StudentDtos;
import com.fdzcxy.jwc.academic.student.service.GraduationService;
import com.fdzcxy.jwc.academic.student.service.StudentService;
import com.fdzcxy.jwc.common.api.PageQuery;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 学籍管理接口：主档、注册、异动、认定、处分、毕业审核与证书。
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";
    private static final String STUDENT = "hasRole('STUDENT')";

    private final StudentService studentService;
    private final GraduationService graduationService;

    public StudentController(StudentService studentService, GraduationService graduationService) {
        this.studentService = studentService;
        this.graduationService = graduationService;
    }

    private PageQuery page(Integer pageNum, Integer pageSize) {
        PageQuery q = new PageQuery();
        q.setPageNum(pageNum == null ? 1 : pageNum);
        q.setPageSize(pageSize == null ? 10 : pageSize);
        return q;
    }

    private ResponseEntity<byte[]> csv(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(bytes);
    }

    @GetMapping
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> list(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Long deptId,
                                                        @RequestParam(required = false) Long majorId,
                                                        @RequestParam(required = false) Long classId,
                                                        @RequestParam(required = false) Integer gradeYear,
                                                        @RequestParam(required = false) String studyStatus,
                                                        @RequestParam(defaultValue = "1") Integer pageNum,
                                                        @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listStudents(page(pageNum, pageSize), keyword, deptId, majorId, classId,
                gradeYear, studyStatus));
    }

    @GetMapping("/{id}/360")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> detail360(@PathVariable Long id) {
        return Result.ok(studentService.detail360(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody StudentDtos.StudentUpdateDTO dto) {
        studentService.updateStudent(id, dto);
        return Result.ok();
    }

    @PostMapping("/import")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> importCsv(@RequestPart("file") MultipartFile file) {
        return Result.ok(studentService.importCsv(file));
    }

    @GetMapping("/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> export() {
        return csv(studentService.exportStudents(), "students.csv");
    }

    @GetMapping("/me")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> me() {
        return Result.ok(studentService.myInfo());
    }

    @GetMapping("/registrations")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> registrations(@RequestParam(required = false) Long termId,
                                                                 @RequestParam(required = false) String status,
                                                                 @RequestParam(defaultValue = "1") Integer pageNum,
                                                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listRegistrations(page(pageNum, pageSize), termId, status));
    }

    @PostMapping("/registrations")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> register(@Valid @RequestBody StudentDtos.RegisterDTO dto) {
        return Result.ok(studentService.register(dto));
    }

    @PostMapping("/registrations/batch")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> batchRegister(@Valid @RequestBody StudentDtos.BatchRegisterDTO dto) {
        return Result.ok(studentService.batchRegister(dto));
    }

    @GetMapping("/status-changes")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> statusChanges(@RequestParam(required = false) String status,
                                                                 @RequestParam(required = false) String changeType,
                                                                 @RequestParam(defaultValue = "1") Integer pageNum,
                                                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listStatusChanges(page(pageNum, pageSize), status, changeType));
    }

    @GetMapping("/status-changes/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> statusChangeDetail(@PathVariable Long id) {
        return Result.ok(studentService.statusChangeDetail(id));
    }

    @PostMapping("/status-changes")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> submitStatusChange(@Valid @RequestBody StudentDtos.StatusChangeDTO dto) {
        return Result.ok(studentService.submitStatusChange(dto));
    }

    @PostMapping("/status-changes/{id}/withdraw")
    @PreAuthorize(ADMIN)
    public Result<Void> withdrawStatusChange(@PathVariable Long id) {
        studentService.withdrawStatusChange(id);
        return Result.ok();
    }

    @PostMapping("/status-changes/{id}/dept-audit")
    @PreAuthorize(ADMIN)
    public Result<Void> deptAudit(@PathVariable Long id, @Valid @RequestBody StudentDtos.AuditDTO dto) {
        studentService.deptAudit(id, dto);
        return Result.ok();
    }

    @PostMapping("/status-changes/{id}/academic-audit")
    @PreAuthorize(ADMIN)
    public Result<Void> academicAudit(@PathVariable Long id, @Valid @RequestBody StudentDtos.AuditDTO dto,
                                      @RequestParam(defaultValue = "true") Boolean pass) {
        studentService.academicAudit(id, dto, Boolean.TRUE.equals(pass));
        return Result.ok();
    }

    @GetMapping("/status-changes/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> exportStatusChanges() {
        return csv(studentService.exportStatusChanges(), "status-changes.csv");
    }

    @GetMapping("/major-histories")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> majorHistories(@RequestParam(required = false) Long studentId,
                                                                  @RequestParam(defaultValue = "1") Integer pageNum,
                                                                  @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listMajorHistories(page(pageNum, pageSize), studentId));
    }

    @GetMapping("/credit-recognitions")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> recognitions(@RequestParam(required = false) String status,
                                                                @RequestParam(defaultValue = "1") Integer pageNum,
                                                                @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listRecognitions(page(pageNum, pageSize), status));
    }

    @PostMapping("/credit-recognitions")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> addRecognition(@Valid @RequestBody StudentDtos.RecognitionDTO dto) {
        return Result.ok(studentService.addRecognition(dto));
    }

    @PostMapping("/credit-recognitions/{id}/audit")
    @PreAuthorize(ADMIN)
    public Result<Void> auditRecognition(@PathVariable Long id,
                                         @Valid @RequestBody StudentDtos.RecognitionAuditDTO dto) {
        studentService.auditRecognition(id, dto);
        return Result.ok();
    }

    @GetMapping("/credit-recognitions/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> exportRecognitions() {
        return csv(studentService.exportRecognitions(), "credit-recognitions.csv");
    }

    @GetMapping("/disciplines")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> disciplines(@RequestParam(defaultValue = "1") Integer pageNum,
                                                               @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listDisciplines(page(pageNum, pageSize)));
    }

    @PostMapping("/disciplines")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> createDiscipline(@Valid @RequestBody StudentDtos.DisciplineDTO dto) {
        return Result.ok(studentService.createDiscipline(dto));
    }

    @DeleteMapping("/disciplines/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> removeDiscipline(@PathVariable Long id) {
        studentService.removeDiscipline(id);
        return Result.ok();
    }

    @PostMapping("/study-duration/recalculate")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> recalculateStudyDuration(
            @RequestBody(required = false) StudentDtos.StudyDurationDTO dto) {
        return Result.ok(studentService.recalculateStudyDuration(dto));
    }

    @GetMapping("/study-duration")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> studyDuration(@RequestParam(defaultValue = "1") Integer pageNum,
                                                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(studentService.listStudyDuration(page(pageNum, pageSize)));
    }

    @GetMapping("/graduation-audits")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> graduationAudits(@RequestParam(required = false) Integer gradeYear,
                                                                    @RequestParam(required = false) Long majorId,
                                                                    @RequestParam(required = false) String result,
                                                                    @RequestParam(defaultValue = "1") Integer pageNum,
                                                                    @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(graduationService.listAudits(page(pageNum, pageSize), gradeYear, majorId, result));
    }

    @PostMapping("/graduation-audits/run")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> runGraduation(@Valid @RequestBody StudentDtos.GraduationRunDTO dto) {
        return Result.ok(graduationService.run(dto));
    }

    @GetMapping("/graduation-audits/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> graduationAuditDetail(@PathVariable Long id) {
        return Result.ok(graduationService.detail(id));
    }

    @GetMapping("/graduation-audits/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> exportGraduationAudits() {
        return csv(graduationService.exportAudits(), "graduation-audits.csv");
    }

    @GetMapping("/certificates")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> certificates(@RequestParam(required = false) String type,
                                                                @RequestParam(defaultValue = "1") Integer pageNum,
                                                                @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(graduationService.listCertificates(page(pageNum, pageSize), type));
    }

    @PostMapping("/certificates")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> issueCertificate(@Valid @RequestBody StudentDtos.CertificateDTO dto) {
        return Result.ok(graduationService.issue(dto));
    }

    @PostMapping("/certificates/{id}/replace")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> replaceCertificate(@PathVariable Long id,
                                                          @Valid @RequestBody StudentDtos.CertificateReplaceDTO dto) {
        dto.setOldCertificateId(id);
        return Result.ok(graduationService.replace(dto));
    }

    @PostMapping("/certificates/{id}/revoke")
    @PreAuthorize(ADMIN)
    public Result<Void> revokeCertificate(@PathVariable Long id) {
        graduationService.revoke(id);
        return Result.ok();
    }
}