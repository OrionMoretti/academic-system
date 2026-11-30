#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""从字段字典 Markdown 生成 MySQL 8.0 建表 SQL。

字段字典是唯一事实来源：表名、字段类型、说明、索引都从 02A/02B 解析，
脚本只补公共字段、逻辑删除生成列、索引名和建表选项。
"""
from __future__ import annotations

import hashlib
import re
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
OUT = ROOT / "sql" / "01_schema.sql"

TABLE_RE = re.compile(r"^###\s+(\d+)\.\s+`?([a-z0-9_]+)`?\s+(.+?)\s*$")
ROW_RE = re.compile(r"^\|\s*`?([a-z0-9_]+)`?\s*\|\s*([^|]+?)\s*\|\s*(.*?)\s*\|\s*$")
IDX_RE = re.compile(r"`(UNIQUE\s*)?\((.*?)\)`")


@dataclass
class Table:
    no: int
    name: str
    comment: str
    columns: list[tuple[str, str, str]] = field(default_factory=list)
    indexes: list[tuple[bool, list[str]]] = field(default_factory=list)


def parse_doc(path: Path) -> list[Table]:
    tables: list[Table] = []
    current: Table | None = None
    in_table = False
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.rstrip()
        m = TABLE_RE.match(line)
        if m:
            current = Table(int(m.group(1)), m.group(2), m.group(3).strip())
            tables.append(current)
            in_table = False
            continue
        if current is None:
            continue
        if line.startswith("| 字段 |"):
            in_table = True
            continue
        if line.startswith("|---"):
            continue
        if in_table:
            row = ROW_RE.match(line)
            if row:
                name, typ, desc = row.groups()
                desc = desc.strip().replace("|", "／")
                current.columns.append((name, typ.strip(), desc))
                continue
            if line.strip() == "":
                in_table = False
        if line.startswith("**索引**"):
            for unique, cols in IDX_RE.findall(line):
                parts = [c.strip().strip("`") for c in cols.split(",") if c.strip()]
                if parts:
                    current.indexes.append((bool(unique), parts))
    return tables


def quote_ident(name: str) -> str:
    return "`" + name.replace("`", "``") + "`"


def quote_str(value: str) -> str:
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'"


def short_hash(*parts: str) -> str:
    return hashlib.md5("|".join(parts).encode("utf-8")).hexdigest()[:6]


def index_name(table: str, unique: bool, cols: list[str]) -> str:
    prefix = "uk" if unique else "idx"
    base = f"{prefix}_{table}_" + "_".join(cols)
    if len(base) <= 64:
        return base
    return f"{base[:57]}_{short_hash(table, *cols)}"


def normalize_type(typ: str) -> str:
    # 字段字典里已经带 NOT NULL / DEFAULT 时保留；纯类型后面统一允许 NULL
    return re.sub(r"\s+", " ", typ.strip())


def column_ddl(table: Table) -> list[str]:
    body: list[str] = []
    seen: set[str] = set()
    for name, typ, desc in table.columns:
        if name in seen:
            continue
        seen.add(name)
        comment = desc.replace("\\", "\\\\").replace("'", "''")[:900]
        body.append(f"  {quote_ident(name)} {normalize_type(typ)} COMMENT '{comment}'")

    common = [
        ("id", "BIGINT NOT NULL AUTO_INCREMENT", "主键"),
        ("create_time", "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP", "创建时间"),
        ("update_time", "DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP", "更新时间"),
        ("create_by", "BIGINT NULL", "创建人"),
        ("update_by", "BIGINT NULL", "更新人"),
        ("deleted", "TINYINT NOT NULL DEFAULT 0", "逻辑删除：0 正常 1 删除"),
    ]
    lines: list[str] = []
    for name, typ, comment in common:
        if name not in seen:
            lines.append(f"  {quote_ident(name)} {typ} COMMENT '{comment}'")

    generated: list[str] = []
    uses_active = any("active_flag" in cols for _, cols in table.indexes)
    uses_selected = any("selected_flag" in cols for _, cols in table.indexes)
    if uses_active:
        if table.name == "enroll_selection":
            expr = "IF(deleted = 0 AND status IN ('SUBMITTED','SELECTED','WAITLIST'), 1, NULL)"
        else:
            expr = "IF(deleted = 0, 1, NULL)"
        generated.append(
            f"  {quote_ident('active_flag')} TINYINT GENERATED ALWAYS AS ({expr}) STORED "
            "COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用'"
        )
    if uses_selected:
        generated.append(
            "  `selected_flag` TINYINT GENERATED ALWAYS AS "
            "(IF(deleted = 0 AND status = 'SELECTED', 1, NULL)) STORED "
            "COMMENT '选课生成列：仅已选中状态占唯一键'"
        )
    return lines + body + generated


def build_table(table: Table) -> str:
    cols = column_ddl(table)
    names = set()
    for name, _, _ in table.columns:
        names.add(name)
    names.update({"id", "create_time", "update_time", "create_by", "update_by", "deleted",
                  "active_flag", "selected_flag"})

    indexes: list[str] = []
    used_names: set[str] = set()
    for unique, idx_cols in table.indexes:
        missing = [c for c in idx_cols if c not in names]
        if missing:
            raise SystemExit(f"{table.name}: 索引引用不存在字段 {missing}")
        name = index_name(table.name, unique, idx_cols)
        if name in used_names:
            name = f"{name[:57]}_{short_hash(table.name, *idx_cols, str(len(used_names)))}"
        used_names.add(name)
        kind = "UNIQUE KEY" if unique else "KEY"
        indexes.append(f"  {kind} {quote_ident(name)} ({', '.join(quote_ident(c) for c in idx_cols)})")

    lines = [
        f"DROP TABLE IF EXISTS {quote_ident(table.name)};",
        f"CREATE TABLE {quote_ident(table.name)} (",
        ",\n".join(cols + indexes + [f"  PRIMARY KEY ({quote_ident('id')})"]),
        f") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT={quote_str(table.comment)};",
    ]
    return "\n".join(lines)


def main() -> None:
    tables = parse_doc(DOCS / "02A-字段字典-系统与教学.md") + parse_doc(
        DOCS / "02B-字段字典-成绩与学籍.md"
    )
    tables.sort(key=lambda t: t.no)
    if len(tables) != 116:
        raise SystemExit(f"期望 116 张表，实际解析到 {len(tables)} 张")
    nums = [t.no for t in tables]
    if nums != list(range(1, 117)):
        raise SystemExit(f"表编号不连续: {nums}")

    header = """-- ============================================================
-- 福州大学至诚学院教务管理系统 建表脚本
-- 目标数据库：MySQL 8.0.36（本地 26.x 兼容验证）
-- 字符集：utf8mb4 / utf8mb4_general_ci
-- 说明：外键关系由应用层维护，本脚本不建物理外键。
-- 执行：mysql -uroot -p < sql/01_schema.sql
-- ============================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
CREATE DATABASE IF NOT EXISTS `jwc` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `jwc`;
"""
    footer = "\nSET FOREIGN_KEY_CHECKS = 1;\n"
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(header + "\n\n".join(build_table(t) for t in tables) + footer, encoding="utf-8")
    print(f"generated {len(tables)} tables -> {OUT} ({OUT.stat().st_size} bytes)")


if __name__ == "__main__":
    main()