package com.fdzcxy.jwc;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 福州大学至诚学院教务管理系统启动类。
 * 模块化单体：system / workflow / academic 三个业务模块由 boot 聚合启动。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@MapperScan({"com.fdzcxy.jwc.system.mapper", "com.fdzcxy.jwc.academic.mapper", "com.fdzcxy.jwc.academic.student.mapper",
        "com.fdzcxy.jwc.academic.basedata.mapper", "com.fdzcxy.jwc.academic.plan.mapper",
        "com.fdzcxy.jwc.academic.teaching.mapper",
        "com.fdzcxy.jwc.academic.grade.mapper", "com.fdzcxy.jwc.academic.exam.mapper",
        "com.fdzcxy.jwc.academic.competition.mapper", "com.fdzcxy.jwc.academic.minor.mapper",
        "com.fdzcxy.jwc.academic.warning.mapper",
        "com.fdzcxy.jwc.academic.cms.mapper",
        "com.fdzcxy.jwc.academic.rag.mapper",
        "com.fdzcxy.jwc.academic.application.mapper"})
public class JwcApplication {

    public static void main(String[] args) {
        SpringApplication.run(JwcApplication.class, args);
    }
}