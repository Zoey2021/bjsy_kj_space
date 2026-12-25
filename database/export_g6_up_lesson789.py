#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""只读导出 2021级 六年级上册第7、8、9课学情。

在服务器项目根目录执行（learn-mysql 需在跑）：
  python3 database/export_g6_up_lesson789.py

本机没有 Docker、但能用本机 MySQL 时：
  LEARN_EXPORT_ALLOW_LOCAL=1 python3 database/export_g6_up_lesson789.py

只执行查询，不改库。产物：
  export/2021级第7-9课学情/
  export/2021级第7-9课学情.zip
"""

from __future__ import print_function

import base64
import csv
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
from collections import defaultdict
from datetime import datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "export", "2021级第7-9课学情")
OUT_ZIP = OUT_DIR + ".zip"

STATUS_NAME = {
    "NOT_STARTED": "未开始",
    "IN_PROGRESS": "学习中",
    "COMPLETED": "已完成",
}

LESSONS = [
    {
        "no": 7,
        "like": "第7课%",
        "prefer": ("人工智能", "辅助算法"),
        "folder": "第7课",
        "title": "第7课 用人工智能辅助算法实现",
        "act_word": "探究",
        "act_count": 4,
        "acts": {
            0: "阅读教材",
            1: "探究一：玩游戏，析规则",
            2: "探究二：读代码，懂判断",
            3: "探究三：算法小助手辅助实现",
            4: "探究四：观点投票",
            98: "学习评价",
            99: "课堂小测",
        },
        "export_python": True,
        "quiz": {
            "k1": ("猜数字游戏里，告诉玩家「大了 / 小了」主要用到：",
                   ["只靠顺序结构", "条件判断（分支）", "只靠画图", "随机取消"]),
            "k2": ("玩家猜错后还能继续猜，主要体现：",
                   ["循环结构", "只能猜一次", "不需要输入", "去掉判断"]),
            "a1": ("用算法小助手写程序时，最重要的第一步通常是：",
                   ["随便点生成", "写清晰明确的提示词", "先交空白作业", "关掉运行窗口"]),
            "a2": ("AI 生成代码后，你还应该：",
                   ["完全不看直接交", "运行测试并检查是否符合规则", "永远不要改提示词", "删掉所有注释"]),
            "l1": ("关于「AI 会写程序了，还要不要学编程」，更合理的态度是：",
                   ["完全不用学，全交给 AI", "AI 是工具，人要会提需求、看得懂、改得了", "学编程只是为了背语法", "AI 永远不能帮忙"]),
            "l2": ("给 AI 的提示词写得不清楚时，最可能发生：",
                   ["一定生成满分程序", "生成结果偏离需求，需要你改提示词再试", "计算机会自动读懂你的心思", "不用再测试"]),
        },
    },
    {
        "no": 8,
        "like": "第8课%",
        "prefer": ("算法的多样性", "多样性"),
        "folder": "第8课",
        "title": "第8课 算法的多样性",
        "act_word": "探究",
        "act_count": 4,
        "acts": {
            0: "阅读教材",
            1: "探究一：顺序查找法的流程图补全",
            2: "探究二：折半涂色卡",
            3: "探究三：二分查找法的流程图补全",
            4: "探究四：两种算法跑一跑",
            98: "学习评价",
            99: "课堂小测",
        },
        "export_python": False,
        "quiz": {
            "k1": ("二分查找（折半查找）每次主要做什么？",
                   ["从 1 开始每次加 1 逐个试", "取中间数比较，并丢掉不可能的一半", "随机猜一个数", "把所有数都涂成同一种颜色"]),
            "k2": ("顺序查找法在 1～33 中找 23，通常需要比较多少次（找到为止）？",
                   ["1 次", "4 次", "23 次", "33 次"]),
            "a1": ("同一个问题用顺序查找和二分查找，比较次数差别很大，说明：",
                   ["算法写得越长越好", "不同算法解决问题的效率可能不同", "计算机不需要算法", "只能用一种算法"]),
            "a2": ("如果幸运数不在给定范围内，算法应该：",
                   ["一直循环不停", "输出「未找到」并结束", "随便输出一个数", "忽略范围继续猜"]),
            "l1": ("数字已经排好序、范围又很大时，更合适的通常是：",
                   ["只用顺序查找", "优先考虑二分查找", "不要用任何查找", "只能人工一个个数"]),
            "l2": ("「算法需要多样性」更合理的理解是：",
                   ["算法越多越花哨就好", "面对不同条件，选择更合适的算法", "永远只用最快的一种", "算法和效率无关"]),
        },
    },
    {
        "no": 9,
        "like": "第9课%",
        "prefer": ("算法的评价", "评价方法"),
        "folder": "第9课",
        "title": "第9课 算法的评价方法",
        "act_word": "学习活动",
        "act_count": 3,
        "acts": {
            0: "阅读教材",
            1: "学习活动一：1~100 里找 73",
            2: "学习活动二：范围越来越大",
            3: "学习活动三：换不同的目标数",
            98: "学习评价",
            99: "课堂小测",
        },
        "export_python": False,
        "quiz": {
            "k1": ("评价一个算法好不好，首先要看什么？",
                   ["代码写得越长越好", "先看能不能正确解决问题", "只看用了哪种编程语言", "只看界面好不好看"]),
            "k2": ("一个算法里语句执行的次数，叫做什么？",
                   ["问题规模", "时间频度", "目标数", "正确性"]),
            "a1": ("在 1～100 里找 73，顺序查找循环执行 73 次，二分查找执行 6 次。这说明：",
                   ["两种算法一样快", "同一个问题，不同算法的语句执行次数可能差很多", "二分查找一定要执行 73 次", "顺序查找不用循环"]),
            "a2": ("用二分查找找同一个数 73，范围从 1～1000 扩大到 1～10000000，执行次数从 8 次变成 22 次。这说明：",
                   ["范围变大，次数一定跟着涨 10 倍", "问题规模变大，执行次数通常会变多，但不是按同样倍数涨", "范围变大后次数反而变少", "规模和运行时间没有关系"]),
            "l1": ("在 1～100 里找 1，顺序查找 1 次，二分查找 6 次。更合理的理解是：",
                   ["二分查找永远更快", "目标数不同，哪种算法更快也会变，不能只看一种情况", "顺序查找永远更快", "次数多少和目标数无关"]),
            "l2": ("评价猜数字的算法时，更合适的做法是：",
                   ["只看算法名字好不好听", "先确认能找到数，再比较语句执行次数和运行时间", "语句执行越多越好", "范围越大越不用比较"]),
        },
    },
]

USE_DOCKER = False


def docker_mysql_running():
    proc = subprocess.run(
        ["docker", "inspect", "-f", "{{.State.Running}}", "learn-mysql"],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    return proc.returncode == 0 and proc.stdout.decode("utf-8", "replace").strip() == "true"


def mysql(sql):
    if USE_DOCKER:
        proc = subprocess.run(
            [
                "docker", "exec", "-i", "learn-mysql", "sh", "-c",
                'user="${MYSQL_USER:-root}"; '
                'pass="${MYSQL_PASSWORD:-$MYSQL_ROOT_PASSWORD}"; '
                'db="${MYSQL_DATABASE:-learn_space}"; '
                'mysql --default-character-set=utf8mb4 -N -B -u"$user" -p"$pass" "$db"',
            ],
            input=sql.encode("utf-8"),
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
    else:
        proc = subprocess.run(
            [
                "mysql", "--default-character-set=utf8mb4", "-N", "-B",
                "-uroot", "learn_space", "-e", sql,
            ],
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
    err = proc.stderr.decode("utf-8", "replace")
    err = "\n".join(
        line for line in err.splitlines()
        if "Using a password on the command line interface can be insecure" not in line
    ).strip()
    if proc.returncode != 0:
        sys.stderr.write(err + "\n")
        raise SystemExit("读取数据库失败")
    rows = []
    for line in proc.stdout.decode("utf-8", "replace").splitlines():
        if line == "":
            continue
        rows.append([None if cell == r"\N" else cell for cell in line.split("\t")])
    return rows


def cell(row, idx, default=""):
    if row is None or idx >= len(row) or row[idx] is None:
        return default
    return row[idx]


def q(value):
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''") + "'"


def table_exists(name):
    rows = mysql(
        "SELECT COUNT(*) FROM information_schema.tables "
        "WHERE table_schema=DATABASE() AND table_name=" + q(name)
    )
    return rows and rows[0][0] not in (None, "0")


def column_exists(table, column):
    rows = mysql(
        "SELECT COUNT(*) FROM information_schema.columns "
        "WHERE table_schema=DATABASE() AND table_name=" + q(table)
        + " AND column_name=" + q(column)
    )
    return rows and rows[0][0] not in (None, "0")


def decode_json(b64):
    if not b64:
        return {}
    try:
        raw = base64.b64decode(b64)
        data = json.loads(raw.decode("utf-8"))
        return data if isinstance(data, dict) else {}
    except Exception:
        return {}


def student_no(username):
    raw = (username or "").strip()
    match = re.match(r"^(20\d{2})(\d{2})(\d{2})", raw)
    if match:
        return str(int(match.group(3)))
    match = re.search(r"20\d{2}(\d{2})(\d{2})$", raw)
    if match:
        return str(int(match.group(2)))
    if re.match(r"^\d{1,2}$", raw):
        return str(int(raw))
    return ""


def class_sort_key(name):
    match = re.search(r"2021级\s*0*(\d+)\s*班", name or "")
    if match:
        return (0, int(match.group(1)), name or "")
    return (1, 0, name or "")


def student_sort_key(person):
    try:
        no = int(person.get("no") or 999)
    except Exception:
        no = 999
    return (class_sort_key(person.get("class_name")), no, person.get("name") or "")


def write_csv(path, header, rows):
    folder = os.path.dirname(path)
    if folder and not os.path.isdir(folder):
        os.makedirs(folder)
    with open(path, "w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.writer(handle)
        writer.writerow(header)
        writer.writerows(rows)


def minutes(seconds):
    try:
        return round(int(seconds or 0) / 60.0, 1)
    except Exception:
        return 0


def done_set(obj):
    found = set()
    if not isinstance(obj, dict):
        return found
    if obj.get("stepCompleted") and obj.get("activityIndex") not in (None, ""):
        try:
            found.add(int(obj.get("activityIndex")))
        except Exception:
            pass
    for item in obj.get("completedActivities") or []:
        try:
            found.add(int(item))
        except Exception:
            pass
    if obj.get("type") == "reading" or obj.get("readingCompleted"):
        found.add(0)
    if obj.get("type") == "quiz" or obj.get("quizAnswers") or obj.get("quizScore") is not None:
        found.add(99)
    if obj.get("type") == "evaluation" or obj.get("evaluationAnswers"):
        found.add(98)
    return found


def option_text(bank, question_id, selected):
    item = bank.get(question_id)
    if not item:
        return ""
    options = item[1]
    try:
        idx = int(selected)
    except Exception:
        return ""
    if 0 <= idx < len(options):
        return options[idx]
    return ""


def field_summary(draft):
    if not isinstance(draft, dict):
        return ""
    parts = []
    for field in draft.get("fields") or []:
        if not isinstance(field, dict):
            continue
        kind = field.get("kind")
        if kind == "radio":
            parts.append("%s=%s" % (field.get("name") or "选项", field.get("value") or ""))
        elif kind == "check":
            if field.get("checked"):
                parts.append(field.get("id") or field.get("name") or "已勾选")
        else:
            value = str(field.get("value") or "").replace("\n", " ").strip()
            if not value:
                continue
            key = field.get("id") or field.get("h") or field.get("name") or field.get("table") or "填写"
            parts.append("%s=%s" % (key, value))
    extra = draft.get("extra") if isinstance(draft.get("extra"), dict) else {}
    flags = []
    for key in ("tableHit", "qAll", "openedAssistant", "scored", "voted"):
        if extra.get(key):
            flags.append(str(key))
    if flags:
        parts.append("；".join(flags))
    return "；".join(parts)[:4000]


def looks_like_python(text):
    s = (text or "").strip()
    if len(s) < 12:
        return False
    tokens = ("import ", "def ", "while ", "if ", "print(", "input(", "random", "for ")
    hits = sum(1 for token in tokens if token in s)
    return hits >= 2 or ("import random" in s and "input" in s) or ("print(" in s and "input(" in s)


def pick_field(draft, field_id):
    if not isinstance(draft, dict):
        return ""
    for field in draft.get("fields") or []:
        if isinstance(field, dict) and field.get("id") == field_id:
            return str(field.get("value") or "").strip()
    return ""


def deep_find_python(node):
    best = ""
    stack = [node]
    while stack:
        cur = stack.pop()
        if isinstance(cur, dict):
            stack.extend(cur.values())
        elif isinstance(cur, list):
            stack.extend(cur)
        elif isinstance(cur, str) and looks_like_python(cur) and len(cur) > len(best):
            best = cur
    return best


def extract_python(obj):
    code = ""
    prompt = ""
    if not isinstance(obj, dict):
        return "", ""
    for key in ("pythonCode", "code", "codeText", "sourceCode", "pyCode"):
        val = str(obj.get(key) or "").strip()
        if looks_like_python(val):
            code = val
            break
    for key in ("prompt", "promptText", "userPrompt"):
        val = str(obj.get(key) or "").strip()
        if val:
            prompt = val
            break
    drafts = obj.get("activityDrafts") if isinstance(obj.get("activityDrafts"), dict) else {}
    for key in ("3", "2", "1", "4"):
        draft = drafts.get(key) or drafts.get(int(key) if key.isdigit() else key)
        if not isinstance(draft, dict):
            continue
        found_code = pick_field(draft, "codeInput")
        found_prompt = pick_field(draft, "promptInput")
        prefer = key == "3"
        if found_code and (prefer or not looks_like_python(code) or looks_like_python(found_code)):
            if prefer or looks_like_python(found_code) or len(found_code) > len(code):
                code = found_code
        if found_prompt and (prefer or not prompt):
            prompt = found_prompt
        extra = draft.get("extra") if isinstance(draft.get("extra"), dict) else {}
        for extra_key in ("pythonCode", "code", "codeText"):
            val = str(extra.get(extra_key) or "").strip()
            if looks_like_python(val) and (prefer or not looks_like_python(code)):
                code = val
    if not looks_like_python(code):
        deep = deep_find_python(obj)
        if deep:
            code = deep
    return code, prompt


def safe_name(text):
    cleaned = re.sub(r'[\\/:*?"<>|\s]+', "_", str(text or "").strip())
    return cleaned or "未命名"


def find_lesson(meta):
    rows = mysql(
        "SELECT cl.id, cl.title "
        "FROM course_lesson cl "
        "JOIN course_unit cu ON cu.id = cl.unit_id "
        "JOIN course_grade cg ON cg.id = cu.grade_id "
        "WHERE cg.textbook_type='MAIN' AND cg.name='六年级上册' "
        "AND cl.title LIKE " + q(meta["like"]) + " "
        "ORDER BY cl.id"
    )
    if not rows:
        raise SystemExit("没有找到六年级上册" + meta["title"])
    chosen = rows[0]
    for row in rows:
        title = row[1] or ""
        if any(word in title for word in meta["prefer"]):
            chosen = row
            break
    return int(chosen[0]), chosen[1]


def load_people():
    classes = mysql("SELECT id, IFNULL(name,''), IFNULL(grade_name,'') FROM sys_class ORDER BY name")
    target_ids = []
    print("班级核对：")
    for row in classes:
        name = cell(row, 1)
        if "2021级" in name:
            target_ids.append(int(row[0]))
            print("  纳入 %s" % name)
    if not target_ids:
        raise SystemExit("没有找到名称里带「2021级」的班级")

    id_sql = ",".join(str(i) for i in sorted(set(target_ids)))
    tier_col = "u.tier_override" if column_exists("sys_user", "tier_override") else "NULL"
    students = mysql(
        "SELECT u.id, u.username, u.real_name, IFNULL(u.class_id,''), IFNULL(c.name,'未分班'), "
        "IFNULL(t.real_name,''), " + tier_col + ", IFNULL(u.status,1) "
        "FROM sys_user u "
        "LEFT JOIN sys_class c ON c.id=u.class_id "
        "LEFT JOIN sys_user t ON t.id=c.teacher_id "
        "WHERE u.role='STUDENT' AND u.class_id IN (" + id_sql + ") "
        "ORDER BY c.name, u.username"
    )
    people = {}
    for row in students:
        sid = int(row[0])
        people[sid] = {
            "id": sid,
            "username": cell(row, 1),
            "name": cell(row, 2),
            "class_id": cell(row, 3),
            "class_name": cell(row, 4),
            "teacher": cell(row, 5),
            "tier": cell(row, 6),
            "status": cell(row, 7),
            "no": student_no(cell(row, 1)),
        }
    print("2021级学生：%d 人，班级：%d 个" % (len(people), len(target_ids)))
    return people


def export_lesson(meta, people):
    lesson_id, lesson_title = find_lesson(meta)
    act_count = meta["act_count"]
    act_word = meta["act_word"]
    act_name = meta["acts"]
    quiz_bank = meta["quiz"]
    out_dir = os.path.join(OUT_DIR, meta["folder"])
    if os.path.isdir(out_dir):
        shutil.rmtree(out_dir)
    os.makedirs(out_dir)

    print("课时：%s（id=%s）" % (lesson_title, lesson_id))

    progress = {}
    for row in mysql(
        "SELECT student_id, status, progress_percent, study_seconds, "
        "DATE_FORMAT(last_visit_at,'%Y-%m-%d %H:%i:%s'), "
        "DATE_FORMAT(completed_at,'%Y-%m-%d %H:%i:%s') "
        "FROM learn_progress WHERE lesson_id=" + str(lesson_id)
    ):
        progress[int(row[0])] = row

    pretest = {}
    if table_exists("learn_pretest_g6"):
        for row in mysql(
            "SELECT student_id, IFNULL(level_code,''), total_score, "
            "DATE_FORMAT(submitted_at,'%Y-%m-%d %H:%i:%s') FROM learn_pretest_g6"
        ):
            pretest[int(row[0])] = row

    logs = []
    if table_exists("learn_submission_log"):
        logs = mysql(
            "SELECT l.student_id, IFNULL(l.activity_index,''), IFNULL(l.activity_key,''), "
            "IFNULL(l.score,''), IFNULL(l.study_seconds,0), "
            "DATE_FORMAT(l.created_at,'%Y-%m-%d %H:%i:%s'), "
            "REPLACE(REPLACE(TO_BASE64(l.content_json),'\\n',''),'\\r','') "
            "FROM learn_submission_log l WHERE l.lesson_id=" + str(lesson_id) + " ORDER BY l.created_at, l.id"
        )

    latest = {}
    for row in mysql(
        "SELECT s.student_id, IFNULL(s.score,''), IFNULL(s.study_seconds,0), "
        "DATE_FORMAT(s.submitted_at,'%Y-%m-%d %H:%i:%s'), "
        "DATE_FORMAT(s.updated_at,'%Y-%m-%d %H:%i:%s'), "
        "REPLACE(REPLACE(TO_BASE64(s.content_json),'\\n',''),'\\r','') "
        "FROM learn_submission s "
        "JOIN course_task t ON t.id=s.task_id "
        "WHERE t.lesson_id=" + str(lesson_id)
    ):
        latest[int(row[0])] = row

    visits = []
    if table_exists("learn_visit_log"):
        visits = mysql(
            "SELECT student_id, IFNULL(duration_sec,0), IFNULL(page_url,''), "
            "DATE_FORMAT(visited_at,'%Y-%m-%d %H:%i:%s') "
            "FROM learn_visit_log WHERE lesson_id=" + str(lesson_id) + " ORDER BY visited_at, id"
        )

    hints = []
    if table_exists("learn_hint_log"):
        hints = mysql(
            "SELECT student_id, activity_index, hint_index, "
            "DATE_FORMAT(created_at,'%Y-%m-%d %H:%i:%s') "
            "FROM learn_hint_log WHERE lesson_id=" + str(lesson_id) + " ORDER BY created_at, id"
        )

    by_student_logs = defaultdict(list)
    for row in logs:
        sid = int(row[0])
        if sid not in people:
            continue
        by_student_logs[sid].append((row, decode_json(cell(row, 6))))

    first_done = defaultdict(dict)
    quiz_final = {}
    eval_final = {}
    python_final = {}
    for sid, items in by_student_logs.items():
        for row, obj in items:
            when = cell(row, 5)
            for act in done_set(obj):
                if act not in first_done[sid]:
                    first_done[sid][act] = when
            if obj.get("type") == "quiz" or obj.get("quizAnswers"):
                quiz_final[sid] = (when, obj, cell(row, 3))
            if obj.get("type") == "evaluation" or obj.get("evaluationAnswers"):
                eval_final[sid] = (when, obj)
            if meta["export_python"]:
                code, prompt = extract_python(obj)
                if code or prompt:
                    python_final[sid] = (code, prompt, when)

    for sid, row in latest.items():
        if sid not in people:
            continue
        obj = decode_json(cell(row, 5))
        when = cell(row, 4) or cell(row, 3)
        for act in done_set(obj):
            if act not in first_done[sid]:
                first_done[sid][act] = when
        if sid not in quiz_final and (obj.get("type") == "quiz" or obj.get("quizAnswers")):
            quiz_final[sid] = (when, obj, cell(row, 1))
        if sid not in eval_final and (obj.get("type") == "evaluation" or obj.get("evaluationAnswers")):
            eval_final[sid] = (when, obj)
        if meta["export_python"]:
            code, prompt = extract_python(obj)
            old = python_final.get(sid)
            if code or prompt:
                if old is None or (code and len(code) >= len(old[0] or "")):
                    python_final[sid] = (code, prompt or (old[1] if old else ""), when)

    visit_stat = defaultdict(lambda: {"count": 0, "seconds": 0, "first": "", "last": ""})
    for row in visits:
        sid = int(row[0])
        if sid not in people:
            continue
        stat = visit_stat[sid]
        stat["count"] += 1
        try:
            stat["seconds"] += int(cell(row, 1) or 0)
        except Exception:
            pass
        when = cell(row, 3)
        if not stat["first"]:
            stat["first"] = when
        stat["last"] = when

    hint_count = defaultdict(int)
    for row in hints:
        sid = int(row[0])
        if sid in people:
            hint_count[sid] += 1

    ordered = sorted(people.values(), key=student_sort_key)
    student_rows = []
    quiz_rows = []
    eval_rows = []
    class_bucket = defaultdict(list)

    for person in ordered:
        sid = person["id"]
        prog = progress.get(sid)
        status = cell(prog, 1) if prog else "NOT_STARTED"
        study_seconds = cell(prog, 3, "0") if prog else "0"
        pre = pretest.get(sid)
        drafts = {}
        latest_obj = decode_json(cell(latest.get(sid), 5)) if sid in latest else {}
        if isinstance(latest_obj.get("activityDrafts"), dict):
            drafts = latest_obj["activityDrafts"]
        q_when, q_obj, q_score_col = quiz_final.get(sid, ("", {}, ""))
        e_when, e_obj = eval_final.get(sid, ("", {}))
        q_answers = q_obj.get("quizAnswers") or []
        if q_obj.get("type") == "quiz" and isinstance(q_obj.get("answers"), list):
            q_answers = q_obj.get("answers")
        e_answers = e_obj.get("evaluationAnswers") or []
        if e_obj.get("type") == "evaluation" and isinstance(e_obj.get("answers"), list):
            e_answers = e_obj.get("answers")
        if not isinstance(q_answers, list):
            q_answers = []
        if not isinstance(e_answers, list):
            e_answers = []
        quiz_score = q_obj.get("quizScore")
        if quiz_score is None and q_score_col != "":
            quiz_score = q_score_col
        eval_labels = []
        for answer in e_answers:
            if isinstance(answer, dict):
                eval_labels.append(answer.get("label") or "")
        while len(eval_labels) < 3:
            eval_labels.append("")
        vstat = visit_stat[sid]
        py_code, py_prompt, py_when = python_final.get(sid, ("", "", ""))

        row = [
            person["class_name"], person["teacher"], person["name"], person["no"], person["username"],
            cell(pre, 1) if pre else "", cell(pre, 2) if pre else "", cell(pre, 3) if pre else "",
            person["tier"],
            STATUS_NAME.get(status, status),
            cell(prog, 2, "0") if prog else "0",
            study_seconds, minutes(study_seconds),
            vstat["first"] or (cell(prog, 4) if prog else ""),
            cell(prog, 4) if prog else vstat["last"],
            cell(prog, 5) if prog else "",
        ]
        for i in range(1, act_count + 1):
            row.append(first_done[sid].get(i, ""))
        row.append(first_done[sid].get(0, ""))
        for i in range(1, act_count + 1):
            row.append("是" if i in first_done[sid] else "否")
        row.extend([
            quiz_score if quiz_score is not None else "",
            q_obj.get("correctCount", ""),
            q_obj.get("totalQuestions", ""),
            q_when,
            eval_labels[0], eval_labels[1], eval_labels[2], e_when,
            hint_count[sid],
            vstat["count"], vstat["seconds"], minutes(vstat["seconds"]),
        ])
        if meta["export_python"]:
            row.extend(["是" if py_code else "否", py_when, py_prompt])
        for i in range(1, act_count + 1):
            draft = drafts.get(str(i)) or drafts.get(i)
            row.append(field_summary(draft))
        student_rows.append(row)
        class_bucket[person["class_name"]].append(row)

        for idx, answer in enumerate(q_answers, start=1):
            if not isinstance(answer, dict):
                continue
            qid = answer.get("questionId") or ""
            selected = answer.get("selected")
            stem = quiz_bank.get(qid, ("", []))[0] if qid in quiz_bank else (answer.get("stem") or "")
            quiz_rows.append([
                person["class_name"], person["name"], person["no"], q_when,
                idx, qid, answer.get("dimension") or "", stem,
                "" if selected is None else int(selected) + 1,
                option_text(quiz_bank, qid, selected) or (answer.get("label") or ""),
                "对" if answer.get("isCorrect") else "错",
                "" if answer.get("correct") is None else int(answer.get("correct")) + 1,
            ])
        for idx, answer in enumerate(e_answers, start=1):
            if not isinstance(answer, dict):
                continue
            eval_rows.append([
                person["class_name"], person["name"], person["no"], e_when,
                idx, answer.get("questionId") or "", answer.get("aspect") or "",
                "" if answer.get("selected") is None else int(answer.get("selected")) + 1,
                answer.get("label") or "",
            ])

    t0 = 16
    done0 = 17 + act_count
    quiz_score_idx = 17 + 2 * act_count
    quiz_when_idx = quiz_score_idx + 3
    eval_when_idx = quiz_score_idx + 7
    study_min_idx = 12
    status_idx = 9
    first_idx = 13

    header_student = [
        "班级", "任课教师", "姓名", "学号", "账号",
        "前测等级", "前测总分", "前测提交时间", "教师指定支架档",
        "本课状态", "进度百分比", "累计学习秒", "累计学习分钟",
        "首次进入", "最近进入", "标记完成时间",
    ]
    for i in range(1, act_count + 1):
        header_student.append("%s%d完成时间" % (act_word, i))
    header_student.append("阅读教材时间")
    for i in range(1, act_count + 1):
        header_student.append("%s%d完成" % (act_word, i))
    header_student.extend([
        "小测得分", "小测答对题数", "小测题数", "小测提交时间",
        "学习评价1", "学习评价2", "学习评价3", "学习评价提交时间",
        "支架提示次数", "访问次数", "访问记录秒数", "访问记录分钟",
    ])
    if meta["export_python"]:
        header_student.extend(["已交Python代码", "代码最近提交时间", "提示词"])
    for i in range(1, act_count + 1):
        header_student.append("%s%d填写" % (act_word, i))
    write_csv(os.path.join(out_dir, "01-学生总表.csv"), header_student, student_rows)

    summary = []
    for class_name in sorted(class_bucket, key=class_sort_key):
        rows = class_bucket[class_name]

        def count_yes(index, current=rows):
            return sum(1 for item in current if item[index] == "是")

        def count_filled(index, current=rows):
            return sum(1 for item in current if str(item[index]).strip() != "")

        scores = []
        for item in rows:
            try:
                if str(item[quiz_score_idx]).strip() != "":
                    scores.append(float(item[quiz_score_idx]))
            except Exception:
                pass
        studied = sum(
            1 for item in rows
            if item[status_idx] != "未开始" or item[first_idx]
            or any(item[t0 + i - 1] for i in range(1, act_count + 1))
        )
        done_counts = [count_yes(done0 + i - 1) for i in range(1, act_count + 1)]
        all_done = sum(
            1 for item in rows
            if all(item[done0 + i - 1] == "是" for i in range(1, act_count + 1))
        )
        summary.append([
            class_name, rows[0][1], len(rows), studied,
        ] + done_counts + [
            all_done,
            count_filled(quiz_when_idx),
            round(sum(scores) / len(scores), 1) if scores else "",
            count_filled(eval_when_idx),
            round(sum(float(item[study_min_idx] or 0) for item in rows) / len(rows), 1),
        ])

    header_summary = ["班级", "任课教师", "学生人数", "进入过本课"]
    for i in range(1, act_count + 1):
        header_summary.append("完成%s%d" % (act_word, i))
    header_summary.extend(["全部活动都完成", "已交课堂小测", "小测平均分", "已交学习评价", "人均学习分钟"])
    write_csv(os.path.join(out_dir, "00-班级汇总.csv"), header_summary, summary)

    timeline = []
    for sid, items in by_student_logs.items():
        person = people.get(sid)
        if not person:
            continue
        for row, obj in items:
            try:
                act = int(cell(row, 1)) if cell(row, 1) != "" else None
            except Exception:
                act = None
            if act is None:
                if obj.get("type") == "quiz":
                    act = 99
                elif obj.get("type") == "evaluation":
                    act = 98
                elif obj.get("type") == "reading":
                    act = 0
            timeline.append([
                cell(row, 5), person["class_name"], person["name"], person["no"],
                act_name.get(act, cell(row, 2) or "提交"),
                cell(row, 3), cell(row, 4),
            ])
    timeline.sort(key=lambda item: (item[0], class_sort_key(item[1]), item[3]))
    write_csv(
        os.path.join(out_dir, "02-操作时间.csv"),
        ["时间", "班级", "姓名", "学号", "环节", "本次得分", "本次页面停留秒"],
        timeline,
    )
    write_csv(
        os.path.join(out_dir, "03-课堂小测.csv"),
        ["班级", "姓名", "学号", "提交时间", "题序", "题号", "维度", "题目", "所选序号", "所选文字", "对错", "正确序号"],
        quiz_rows,
    )
    write_csv(
        os.path.join(out_dir, "04-学习评价.csv"),
        ["班级", "姓名", "学号", "提交时间", "题序", "题号", "方面", "所选序号", "所选文字"],
        eval_rows,
    )

    visit_rows = []
    for row in visits:
        person = people.get(int(row[0]))
        if not person:
            continue
        visit_rows.append([
            cell(row, 3), person["class_name"], person["name"], person["no"],
            cell(row, 1), minutes(cell(row, 1)), cell(row, 2),
        ])
    write_csv(
        os.path.join(out_dir, "05-访问记录.csv"),
        ["进入时间", "班级", "姓名", "学号", "本次停留秒", "本次停留分钟", "页面"],
        visit_rows,
    )

    hint_rows = []
    for row in hints:
        person = people.get(int(row[0]))
        if not person:
            continue
        try:
            act = int(row[1])
        except Exception:
            act = None
        hint_rows.append([
            cell(row, 3), person["class_name"], person["name"], person["no"],
            act_name.get(act, row[1]), row[1], row[2],
        ])
    write_csv(
        os.path.join(out_dir, "06-支架提示.csv"),
        ["时间", "班级", "姓名", "学号", "环节", "环节序号", "第几层提示"],
        hint_rows,
    )

    if meta["export_python"]:
        py_dir = os.path.join(out_dir, "python")
        os.makedirs(py_dir)
        code_rows = []
        for person in ordered:
            code, prompt, when = python_final.get(person["id"], ("", "", ""))
            filename = ""
            if code:
                filename = "%s_%s_%s.py" % (
                    safe_name(person["class_name"]),
                    safe_name(person["no"] or "无学号"),
                    safe_name(person["name"]),
                )
                with open(os.path.join(py_dir, filename), "w", encoding="utf-8") as handle:
                    handle.write(code if code.endswith("\n") else code + "\n")
            code_rows.append([
                person["class_name"], person["name"], person["no"],
                "是" if code else "否", when, filename, prompt,
            ])
        write_csv(
            os.path.join(out_dir, "07-探究三代码清单.csv"),
            ["班级", "姓名", "学号", "已交代码", "最近提交时间", "文件名", "提示词"],
            code_rows,
        )

    entered = sum(1 for item in student_rows if item[status_idx] != "未开始" or item[first_idx])
    quizzed = sum(1 for item in student_rows if str(item[quiz_when_idx]).strip())
    print("  进入过本课 %d 人，已交小测 %d 人" % (entered, quizzed))
    return {
        "lesson": lesson_title,
        "students": len(student_rows),
        "entered": entered,
        "quizzed": quizzed,
    }


def zip_dir(src, dest):
    if os.path.exists(dest):
        os.remove(dest)
    with zipfile.ZipFile(dest, "w", zipfile.ZIP_DEFLATED) as zf:
        for folder, _, files in os.walk(src):
            for name in files:
                path = os.path.join(folder, name)
                zf.write(path, os.path.relpath(path, os.path.dirname(src)))


def main():
    global USE_DOCKER
    USE_DOCKER = docker_mysql_running()
    if not USE_DOCKER:
        if os.environ.get("LEARN_EXPORT_ALLOW_LOCAL") == "1":
            print("未找到 learn-mysql，改用本机 MySQL 做核对。")
        else:
            raise SystemExit("没有找到正在运行的 learn-mysql。请在宝塔终端、项目目录里执行。")

    if os.path.isdir(OUT_DIR):
        shutil.rmtree(OUT_DIR)
    os.makedirs(OUT_DIR)

    people = load_people()
    reports = []
    for meta in LESSONS:
        reports.append(export_lesson(meta, people))

    note = os.path.join(OUT_DIR, "说明.txt")
    with open(note, "w", encoding="utf-8") as handle:
        handle.write("2021级 六年级上册第7、8、9课学情导出\n")
        handle.write("导出时间：%s\n" % datetime.now().strftime("%Y-%m-%d %H:%M:%S"))
        handle.write("范围：班级名称含「2021级」的学生\n")
        handle.write("本文件含学生姓名、学号和成绩，只给本校老师使用，不要外传。\n\n")
        for item in reports:
            handle.write("%s：学生 %d 人，进入过本课 %d 人，已交小测 %d 人\n" % (
                item["lesson"], item["students"], item["entered"], item["quizzed"]
            ))
        handle.write("\n每课文件夹里：\n")
        handle.write("  00-班级汇总.csv\n")
        handle.write("  01-学生总表.csv\n")
        handle.write("  02-操作时间.csv\n")
        handle.write("  03-课堂小测.csv\n")
        handle.write("  04-学习评价.csv\n")
        handle.write("  05-访问记录.csv\n")
        handle.write("  06-支架提示.csv\n")
        handle.write("第7课另有 07-探究三代码清单.csv 和 python 文件夹。\n")

    zip_dir(OUT_DIR, OUT_ZIP)
    print("已写出：%s" % OUT_ZIP)
    print("G6_LESSON789_EXPORT_OK")


if __name__ == "__main__":
    main()
