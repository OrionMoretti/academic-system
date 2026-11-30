# -*- coding: utf-8 -*-
"""从 sql/01_schema.sql 生成模块 2 的 MyBatis-Plus 实体与 Mapper。

只生成模块 2 用到的表；公共字段由 BaseEntity 提供，不重复生成。
脚本是幂等的：重复执行会覆盖同名文件。
"""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent.parent
SCHEMA = ROOT / "sql" / "01_schema.sql"
JAVA = ROOT / "jwc-academic" / "src" / "main" / "java"

TABLES = {
    "sys_dept": ("basedata", "SysDept"),
    "base_major": ("basedata", "BaseMajor"),
    "base_major_direction": ("basedata", "BaseMajorDirection"),
    "base_grade": ("basedata", "BaseGrade"),
    "base_class": ("basedata", "BaseClass"),
    "base_term": ("basedata", "BaseTerm"),
    "base_calendar": ("basedata", "BaseCalendar"),
    "base_course_category": ("basedata", "BaseCourseCategory"),
    "base_course": ("basedata", "BaseCourse"),
    "base_building": ("basedata", "BaseBuilding"),
    "base_classroom": ("basedata", "BaseClassroom"),
    "base_teacher": ("basedata", "BaseTeacher"),
    "base_teacher_course": ("basedata", "BaseTeacherCourse"),
    "base_time_slot": ("basedata", "BaseTimeSlot"),
    "base_course_prerequisite": ("basedata", "BaseCoursePrerequisite"),
    "base_course_link": ("basedata", "BaseCourseLink"),
    "plan_program": ("plan", "PlanProgram"),
    "plan_program_course": ("plan", "PlanProgramCourse"),
    "plan_course_prerequisite": ("plan", "PlanCoursePrerequisite"),
    "plan_credit_requirement": ("plan", "PlanCreditRequirement"),
    "plan_credit_substitution": ("plan", "PlanCreditSubstitution"),
}

SKIP = {"id", "create_time", "update_time", "create_by", "update_by", "deleted", "active_flag"}

TYPE_MAP = [
    (re.compile(r"^BIGINT"), "Long"),
    (re.compile(r"^(INT|TINYINT|SMALLINT|MEDIUMINT)"), "Integer"),
    (re.compile(r"^DECIMAL|^NUMERIC"), "BigDecimal"),
    (re.compile(r"^DATE$"), "LocalDate"),
    (re.compile(r"^DATETIME|^TIMESTAMP"), "LocalDateTime"),
    (re.compile(r"^TIME$"), "LocalTime"),
]
IMPORTS = {
    "BigDecimal": "java.math.BigDecimal",
    "LocalDate": "java.time.LocalDate",
    "LocalDateTime": "java.time.LocalDateTime",
    "LocalTime": "java.time.LocalTime",
}


def camel(name: str) -> str:
    parts = name.split("_")
    return parts[0] + "".join(p[:1].upper() + p[1:] for p in parts[1:])


def java_type(sql_type: str) -> str:
    for pattern, java in TYPE_MAP:
        if pattern.search(sql_type):
            return java
    return "String"


def parse_tables(text: str):
    blocks = {}
    for m in re.finditer(r"CREATE TABLE `(\w+)` \((.*?)\n\) ENGINE=", text, re.S):
        table, body = m.group(1), m.group(2)
        cols = []
        for line in body.splitlines():
            cm = re.match(r"\s*`(\w+)`\s+([A-Z]+(?:\([^)]*\))?)", line)
            if cm and cm.group(1) not in SKIP:
                cols.append((cm.group(1), java_type(cm.group(2))))
        blocks[table] = cols
    return blocks


def main():
    blocks = parse_tables(SCHEMA.read_text(encoding="utf-8"))
    for table, (module, cls) in TABLES.items():
        if table not in blocks:
            raise SystemExit(f"missing table in schema: {table}")
        cols = blocks[table]
        pkg = f"com.fdzcxy.jwc.academic.{module}"
        entity_dir = JAVA / "com" / "fdzcxy" / "jwc" / "academic" / module / "entity"
        mapper_dir = JAVA / "com" / "fdzcxy" / "jwc" / "academic" / module / "mapper"
        entity_dir.mkdir(parents=True, exist_ok=True)
        mapper_dir.mkdir(parents=True, exist_ok=True)

        imports = {"com.baomidou.mybatisplus.annotation.TableName",
                   "com.fdzcxy.jwc.framework.mybatis.BaseEntity",
                   "lombok.Data", "lombok.EqualsAndHashCode"}
        imports |= {IMPORTS[t] for _, t in cols if t in IMPORTS}
        imp = "\n".join(f"import {x};" for x in sorted(imports))
        fields = "\n".join(f"    /** {c} */\n    private {t} {camel(c)};" for c, t in cols)
        entity = f"""package {pkg}.entity;

{imp}

/**
 * {table} 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("{table}")
public class {cls} extends BaseEntity {{

{fields}
}}
"""
        (entity_dir / f"{cls}.java").write_text(entity, encoding="utf-8")

        mapper = f"""package {pkg}.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import {pkg}.entity.{cls};
import org.apache.ibatis.annotations.Mapper;

/**
 * {table} Mapper。
 */
@Mapper
public interface {cls}Mapper extends BaseMapper<{cls}> {{
}}
"""
        (mapper_dir / f"{cls}Mapper.java").write_text(mapper, encoding="utf-8")
        print(f"generated {cls} ({len(cols)} fields)")


if __name__ == "__main__":
    main()