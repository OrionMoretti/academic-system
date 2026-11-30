# -*- coding: utf-8 -*-
"""根据 sql/01_schema.sql 生成模块 3（开课与排课）的实体与 Mapper。

只处理 9 张教学运行表；公共字段 id/create_time/update_time/create_by/update_by/deleted
由 BaseEntity 提供，不在实体中重复声明。
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCHEMA = os.path.join(ROOT, "sql", "01_schema.sql")
BASE = os.path.join(ROOT, "jwc-academic", "src", "main", "java", "com", "fdzcxy", "jwc", "academic", "teaching")
ENTITY_DIR = os.path.join(BASE, "entity")
MAPPER_DIR = os.path.join(BASE, "mapper")

TABLES = {
    "teach_course_plan": "TeachCoursePlan",
    "teach_class": "TeachClass",
    "teach_class_teacher": "TeachClassTeacher",
    "teach_class_scope": "TeachClassScope",
    "teach_schedule": "TeachSchedule",
    "teach_adjust_apply": "TeachAdjustApply",
    "teach_classroom_borrow": "TeachClassroomBorrow",
    "teach_classroom_borrow_item": "TeachClassroomBorrowItem",
    "teach_textbook": "TeachTextbook",
}

SKIP = {"id", "create_time", "update_time", "create_by", "update_by", "deleted"}
TYPE_MAP = {
    "BIGINT": "Long",
    "INT": "Integer",
    "TINYINT": "Integer",
    "SMALLINT": "Integer",
    "DECIMAL": "BigDecimal",
    "VARCHAR": "String",
    "TEXT": "String",
    "JSON": "String",
    "DATE": "LocalDate",
    "DATETIME": "LocalDateTime",
    "TIME": "LocalTime",
    "TIMESTAMP": "LocalDateTime",
    "CHAR": "String",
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
        columns.append({
            "name": name,
            "field": camel(name),
            "type": TYPE_MAP.get(sql_type, "String"),
            "comment": (re.search(r"COMMENT\s+'([^']*)'", rest).group(1) if re.search(r"COMMENT\s+'([^']*)'", rest) else name),
        })
    return columns


def main():
    text = open(SCHEMA, encoding="utf-8").read()
    os.makedirs(ENTITY_DIR, exist_ok=True)
    os.makedirs(MAPPER_DIR, exist_ok=True)
    for table, cls in TABLES.items():
        m = re.search(rf"CREATE TABLE `{table}` \((.*?)\n\) ENGINE", text, re.S)
        if not m:
            raise SystemExit(f"table not found: {table}")
        cols = parse_columns(m.group(1))
        imports = ["com.baomidou.mybatisplus.annotation.TableName", "com.fdzcxy.jwc.framework.mybatis.BaseEntity", "lombok.Data", "lombok.EqualsAndHashCode"]
        if any(c["type"] == "BigDecimal" for c in cols):
            imports.append("java.math.BigDecimal")
        if any(c["type"] == "LocalDate" for c in cols):
            imports.append("java.time.LocalDate")
        if any(c["type"] == "LocalDateTime" for c in cols):
            imports.append("java.time.LocalDateTime")
        if any(c["type"] == "LocalTime" for c in cols):
            imports.append("java.time.LocalTime")
        imports = sorted(set(imports))
        body = []
        for c in cols:
            body.append(f"    /** {c['comment']} */\n    private {c['type']} {c['field']};")
        java = (
            "package com.fdzcxy.jwc.academic.teaching.entity;\n\n"
            + "\n".join(f"import {i};" for i in imports)
            + "\n\n/**\n * " + table + " 实体。\n */\n"
            + "@Data\n@EqualsAndHashCode(callSuper = true)\n"
            + f"@TableName(\"{table}\")\n"
            + f"public class {cls} extends BaseEntity {{\n\n"
            + "\n\n".join(body)
            + "\n}\n"
        )
        open(os.path.join(ENTITY_DIR, cls + ".java"), "w", encoding="utf-8").write(java)
        mapper = (
            "package com.fdzcxy.jwc.academic.teaching.mapper;\n\n"
            "import com.baomidou.mybatisplus.core.mapper.BaseMapper;\n"
            "import com.fdzcxy.jwc.academic.teaching.entity." + cls + ";\n"
            "import org.apache.ibatis.annotations.Mapper;\n\n"
            "/** " + table + " Mapper。 */\n"
            "@Mapper\n"
            "public interface " + cls + "Mapper extends BaseMapper<" + cls + "> {\n}\n"
        )
        open(os.path.join(MAPPER_DIR, cls + "Mapper.java"), "w", encoding="utf-8").write(mapper)
        print("generated", cls, len(cols), "fields")


if __name__ == "__main__":
    main()