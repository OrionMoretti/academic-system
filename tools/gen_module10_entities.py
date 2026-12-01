# -*- coding: utf-8 -*-
"""Generate module 10 student entities and mappers from schema."""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCHEMA = os.path.join(ROOT, "sql", "01_schema.sql")
BASE = os.path.join(ROOT, "jwc-academic", "src", "main", "java", "com", "fdzcxy", "jwc", "academic", "student")
ENTITY_DIR = os.path.join(BASE, "entity")
MAPPER_DIR = os.path.join(BASE, "mapper")

TABLES = {
    "base_student": "BaseStudent",
    "stu_register": "StuRegister",
    "stu_status_change": "StuStatusChange",
    "stu_major_history": "StuMajorHistory",
    "stu_credit_recognition": "StuCreditRecognition",
    "stu_graduation_audit": "StuGraduationAudit",
    "stu_graduation_audit_detail": "StuGraduationAuditDetail",
    "stu_certificate": "StuCertificate",
    "stu_discipline": "StuDiscipline",
}

SKIP = {"id", "create_time", "update_time", "create_by", "update_by", "deleted"}
TYPE_MAP = {
    "BIGINT": "Long", "INT": "Integer", "TINYINT": "Integer", "SMALLINT": "Integer",
    "DECIMAL": "BigDecimal", "VARCHAR": "String", "TEXT": "String", "JSON": "String",
    "DATE": "LocalDate", "DATETIME": "LocalDateTime", "TIME": "LocalTime",
    "TIMESTAMP": "LocalDateTime", "CHAR": "String",
}


def camel(name):
    parts = name.split("_")
    return parts[0] + "".join(p.capitalize() for p in parts[1:])


def parse_columns(block):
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
        columns.append({"name": name, "field": camel(name),
                        "type": TYPE_MAP.get(sql_type, "String"),
                        "comment": comment.group(1) if comment else name})
    return columns


def main():
    text = open(SCHEMA, encoding="utf-8").read()
    os.makedirs(ENTITY_DIR, exist_ok=True)
    os.makedirs(MAPPER_DIR, exist_ok=True)
    for table, cls in TABLES.items():
        m = re.search(r"CREATE TABLE `" + table + r"` \((.*?)\n\) ENGINE", text, re.S)
        if not m:
            raise SystemExit("table not found: " + table)
        cols = parse_columns(m.group(1))
        imports = ["com.baomidou.mybatisplus.annotation.TableName",
                   "com.fdzcxy.jwc.framework.mybatis.BaseEntity",
                   "lombok.Data", "lombok.EqualsAndHashCode"]
        if any(c["type"] == "BigDecimal" for c in cols):
            imports.append("java.math.BigDecimal")
        if any(c["type"] == "LocalDate" for c in cols):
            imports.append("java.time.LocalDate")
        if any(c["type"] == "LocalDateTime" for c in cols):
            imports.append("java.time.LocalDateTime")
        body = "\n\n".join("    /** " + c["comment"] + " */\n    private " + c["type"] + " " + c["field"] + ";" for c in cols)
        java = ("package com.fdzcxy.jwc.academic.student.entity;\n\n"
                + "\n".join("import " + i + ";" for i in imports)
                + "\n\n/** " + table + " entity. */\n@Data\n@EqualsAndHashCode(callSuper = true)\n@TableName(\""
                + table + "\")\npublic class " + cls + " extends BaseEntity {\n\n" + body + "\n}\n")
        open(os.path.join(ENTITY_DIR, cls + ".java"), "w", encoding="utf-8").write(java)
        mapper = ("package com.fdzcxy.jwc.academic.student.mapper;\n\n"
                  "import com.baomidou.mybatisplus.core.mapper.BaseMapper;\n"
                  "import com.fdzcxy.jwc.academic.student.entity." + cls + ";\n"
                  "import org.apache.ibatis.annotations.Mapper;\n\n"
                  "/** " + table + " mapper. */\n@Mapper\npublic interface " + cls + "Mapper extends BaseMapper<" + cls + "> {\n}\n")
        open(os.path.join(MAPPER_DIR, cls + "Mapper.java"), "w", encoding="utf-8").write(mapper)
        print(cls)


if __name__ == "__main__":
    main()