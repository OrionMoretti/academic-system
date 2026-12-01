# -*- coding: utf-8 -*-
"""根据 sql/01_schema.sql 生成模块 9（统一申请与审批流）的实体与 Mapper。"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCHEMA = os.path.join(ROOT, "sql", "01_schema.sql")
BASE = os.path.join(ROOT, "jwc-academic", "src", "main", "java", "com", "fdzcxy", "jwc", "academic", "application")
ENTITY_DIR = os.path.join(BASE, "entity")
MAPPER_DIR = os.path.join(BASE, "mapper")

WORKFLOW_TABLES = {
    "wf_definition": "WfDefinition",
    "wf_node_definition": "WfNodeDefinition",
    "wf_instance": "WfInstance",
    "wf_task": "WfTask",
    "wf_record": "WfRecord",
    "wf_urge": "WfUrge",
}
APPLICATION_TABLES = {
    "app_direction_split": "AppDirectionSplit",
    "app_major_transfer": "AppMajorTransfer",
    "app_innovation_credit": "AppInnovationCredit",
    "app_certificate_print": "AppCertificatePrint",
    "app_bank_account_change": "AppBankAccountChange",
    "app_attendance_exemption": "AppAttendanceExemption",
    "app_veteran_exemption": "AppVeteranExemption",
    "app_early_graduation": "AppEarlyGraduation",
    "app_credit_override": "AppCreditOverride",
    "app_extend_study": "AppExtendStudy",
}

SKIP = {"id", "create_time", "update_time", "create_by", "update_by", "deleted"}
TYPE_MAP = {
    "BIGINT": "Long", "INT": "Integer", "TINYINT": "Integer", "SMALLINT": "Integer",
    "DECIMAL": "BigDecimal", "VARCHAR": "String", "TEXT": "String", "JSON": "String",
    "DATE": "LocalDate", "DATETIME": "LocalDateTime", "TIME": "LocalTime",
    "TIMESTAMP": "LocalDateTime", "CHAR": "String",
}


def camel(name: str) -> str:
    parts = name.split("_")
    return parts[0] + "".join(p.capitalize() for p in parts[1:])


def parse_columns(block: str):
    columns = []
    for raw in block.splitlines():
        line = raw.strip()
        m = re.match(r"`([a-z0-9_]+)`\s+([A-Z]+)(?:\([^)]*\))?\s+(.*?),?$", line)
        if not m:
            continue
        name, sql_type, rest = m.group(1), m.group(2), m.group(3)
        if name in SKIP:
            continue
        comment = re.search(r"COMMENT\s+'([^']*)'", rest)
        columns.append({
            "name": name,
            "field": camel(name),
            "type": TYPE_MAP.get(sql_type, "String"),
            "comment": comment.group(1) if comment else name,
        })
    return columns


def main():
    text = open(SCHEMA, encoding="utf-8").read()
    os.makedirs(ENTITY_DIR, exist_ok=True)
    os.makedirs(MAPPER_DIR, exist_ok=True)
    tables = list(WORKFLOW_TABLES.items()) + list(APPLICATION_TABLES.items())
    for table, cls in tables:
        m = re.search(rf"CREATE TABLE `{table}` \((.*?)\n\) ENGINE", text, re.S)
        if not m:
            raise SystemExit(f"table not found: {table}")
        cols = parse_columns(m.group(1))
        imports = ["com.baomidou.mybatisplus.annotation.TableName", "com.fdzcxy.jwc.framework.mybatis.BaseEntity",
                   "lombok.Data", "lombok.EqualsAndHashCode"]
        if any(c["type"] == "BigDecimal" for c in cols):
            imports.append("java.math.BigDecimal")
        if any(c["type"] == "LocalDate" for c in cols):
            imports.append("java.time.LocalDate")
        if any(c["type"] == "LocalDateTime" for c in cols):
            imports.append("java.time.LocalDateTime")
        if any(c["type"] == "LocalTime" for c in cols):
            imports.append("java.time.LocalTime")
        body = "\n\n".join(f"    /** {c['comment']} */\n    private {c['type']} {c['field']};" for c in cols)
        implements = " implements ApplicationForm" if table in APPLICATION_TABLES else ""
        java = (
            "package com.fdzcxy.jwc.academic.application.entity;\n\n"
            + "\n".join(f"import {i};" for i in imports)
            + "\n\n/**\n * " + table + " 实体。\n */\n@Data\n@EqualsAndHashCode(callSuper = true)\n@TableName(\""
            + table + "\")\npublic class " + cls + " extends BaseEntity" + implements + " {\n\n" + body + "\n}\n"
        )
        with open(os.path.join(ENTITY_DIR, cls + ".java"), "w", encoding="utf-8") as f:
            f.write(java)
        mapper = (
            "package com.fdzcxy.jwc.academic.application.mapper;\n\n"
            "import com.baomidou.mybatisplus.core.mapper.BaseMapper;\n"
            "import com.fdzcxy.jwc.academic.application.entity." + cls + ";\n"
            "import org.apache.ibatis.annotations.Mapper;\n\n"
            "/**\n * " + table + " Mapper。\n */\n@Mapper\npublic interface " + cls + "Mapper extends BaseMapper<"
            + cls + "> {\n}\n"
        )
        with open(os.path.join(MAPPER_DIR, cls + "Mapper.java"), "w", encoding="utf-8") as f:
            f.write(mapper)
    print("generated", len(tables), "tables")


if __name__ == "__main__":
    main()