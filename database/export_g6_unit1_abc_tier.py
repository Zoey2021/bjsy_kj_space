#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""按第一单元证据给 2021 级（不含 5 班）建议 ABC 支架档。只读，不改线上档位。"""
from __future__ import print_function

import csv
import json
import os
import re
import sys
import zipfile
from collections import OrderedDict, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import export_g6_up_unit1_quiz as api

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "export", "六年级上册第一单元ABC分档")
OUT_ZIP = OUT_DIR + ".zip"
LESSONS = [143, 144, 145, 146, 147, 148, 149]
INSIGHT_LESSONS = {148: 6, 149: 7}
USE_RATE = 0.30


def class_no(name):
    m = re.search(r"(\d+)班", str(name or ""))
    return int(m.group(1)) if m else 99


def num(v):
    if isinstance(v, bool) or v is None:
        return None
    if isinstance(v, (int, float)):
        return float(v)
    try:
        return float(v)
    except (TypeError, ValueError):
        return None


def pct(n, d):
    if not d:
        return None
    return round(100.0 * n / d, 1)


def assign_tier(rate, quiz, lesson_avg, quiz_slots, quiz_done):
    """返回 (档, 依据)。前测不参与。"""
    high_c = rate is not None and rate >= 75
    mid_c = rate is not None and rate >= 45
    if quiz is None:
        mastery = "missing"
    elif quiz >= 80:
        mastery = "high"
    elif quiz >= 60:
        mastery = "mid"
    elif quiz >= 40:
        mastery = "low"
    else:
        mastery = "poor"
    lesson_conflict = lesson_avg is not None and lesson_avg < 50 and quiz_done >= 2

    if mastery == "high" and high_c and lesson_conflict:
        return "B", "单元小测达到80分，探究也完成较多，但课内小测平均不到50%，两次成绩不一致，先按标准支架"
    if mastery == "high" and high_c:
        if quiz_slots > 0 and quiz_done * 2 < quiz_slots:
            return "B", "单元小测达到80分，探究完成较多，但课内小测缺了大半，先按标准支架"
        return "A", "单元小测80分及以上，纳入统计的探究完成不少于四分之三，按少支架"
    if mastery == "high":
        return "B", "单元小测达到80分，但探究完成不到四分之三，不按少支架"
    if mastery == "mid" and mid_c:
        return "B", "单元小测在60到79分，探究也完成了一部分以上，按标准支架"
    if mastery == "mid":
        return "C", "单元小测在60到79分，但探究完成不到一半，按多支架"
    if mastery == "low" and high_c:
        return "B", "探究完成较多，但单元小测只有40到59分。做完不能单独说明学会，先按标准支架"
    if mastery == "low":
        return "C", "单元小测在40到59分，探究完成也不够，按多支架"
    if mastery == "poor":
        return "C", "单元小测低于40分，按多支架"
    if high_c:
        return "B", "探究完成较多，单元小测未交，暂按标准支架，请确认是否缺考"
    if mid_c:
        return "C", "单元小测未交，探究只完成一部分，按多支架跟进"
    return "C", "探究完成很少或没有记录，单元小测也未交，按多支架。若是缺勤或设备问题，请改档"


def shift_label(initial, tier):
    if initial not in ("A", "B", "C"):
        return "无初档"
    if initial == tier:
        return "与初档相同"
    order = {"A": 0, "B": 1, "C": 2}
    if order[tier] < order[initial]:
        return "比初档少支架"
    return "比初档多支架"


def answer_sig(answers):
    if not isinstance(answers, dict):
        return ""
    clean = {}
    for k, v in answers.items():
        if k == "unsure":
            continue
        if v in (None, "", [], {}):
            continue
        clean[str(k)] = v
    if not clean:
        return ""
    return json.dumps(clean, ensure_ascii=False, sort_keys=True)


def write_csv(path, header, rows):
    with open(path, "w", encoding="utf-8-sig", newline="") as f:
        w = csv.writer(f)
        w.writerow(header)
        w.writerows(rows)


def main():
    token = api.login(api.ADMIN_USER, api.ADMIN_PASS)
    classes = api.http_json("GET", "/api/dashboard/classes", token=token).get("data") or []
    target = []
    for c in classes:
        name = str(c.get("name") or "")
        if name.startswith("2021级") and class_no(name) != 5 and "班" in name:
            target.append(c)
    target.sort(key=lambda c: class_no(c.get("name")))

    student_rows = []
    class_rows = []
    activity_rows = []
    hint_max = 0.0
    counts = OrderedDict((k, 0) for k in ("A", "B", "C"))
    people = 0

    for c in target:
        cid = c["id"]
        cname = c.get("name") or str(cid)
        print("==== %s ====" % cname)
        pre = api.http_json("GET", "/api/teacher/pretest/g6?classId=%s" % cid, token=token).get("data") or {}
        pretest = {}
        for s in pre.get("students") or []:
            pretest[s.get("studentId")] = s

        lessons = []
        for lid in LESSONS:
            dash = api.http_json("GET", "/api/dashboard/lesson/%d/class/%s" % (lid, cid), token=token)
            data = dash.get("data") or {}
            if not data.get("lessonTitle"):
                print("  第%s课读取失败：%s" % (lid, dash.get("message")))
                continue
            total = num(data.get("totalStudents")) or 0
            used = []
            for act in data.get("activities") or []:
                submitted = act.get("submittedCount") or 0
                rate = (submitted / total) if total else 0
                ts = act.get("tierStats") or {}
                for block in ts.values():
                    if isinstance(block, dict):
                        hint_max = max(hint_max, float(block.get("hintAvg") or 0))
                keep = act.get("type") == "INTERACTIVE" and rate >= USE_RATE
                ids = set()
                for stu in act.get("submittedStudents") or []:
                    if stu.get("studentId") is not None:
                        ids.add(stu.get("studentId"))
                if act.get("type") == "INTERACTIVE":
                    activity_rows.append([
                        cname, data.get("lessonTitle"), act.get("title"), submitted,
                        "纳入" if keep else "人数太少，不纳入",
                    ])
                if keep:
                    used.append({
                        "lesson": data.get("lessonTitle"),
                        "title": act.get("title"),
                        "ids": ids,
                    })
                if act.get("type") == "QUIZ" and rate >= USE_RATE:
                    scores = {}
                    for stu in act.get("submittedStudents") or []:
                        scores[stu.get("studentId")] = num(stu.get("score"))
                    used.append({
                        "kind": "quiz",
                        "lesson": data.get("lessonTitle"),
                        "scores": scores,
                    })
            lessons.append({"id": lid, "title": data.get("lessonTitle"), "items": used})

        seconds = {6: {}, 7: {}}
        for lid, no in INSIGHT_LESSONS.items():
            ins = api.http_json(
                "GET", "/api/teacher/learning-insights/%d?classId=%s" % (lid, cid), token=token)
            for s in (ins.get("data") or {}).get("students") or []:
                seconds[no][s.get("studentId")] = int(num(s.get("studySeconds")) or 0)

        quiz_res = api.http_json("GET", "/api/teacher/unit-quiz/221?classId=%s" % cid, token=token)
        qstudents = (quiz_res.get("data") or {}).get("students") or []
        sig_group = defaultdict(list)
        for s in qstudents:
            if not s.get("submitted"):
                continue
            sig = answer_sig(s.get("answers"))
            if sig:
                sig_group[sig].append(s.get("studentId"))
        dup = {}
        for ids in sig_group.values():
            if len(ids) >= 2:
                for sid in ids:
                    dup[sid] = len(ids)

        tasks = [it for les in lessons for it in les["items"] if it.get("kind") != "quiz"]
        quizzes = [it for les in lessons for it in les["items"] if it.get("kind") == "quiz"]
        n_task = len(tasks)
        init_count = {"A": 0, "B": 0, "C": 0, "未测": 0}
        tier_count = {"A": 0, "B": 0, "C": 0}
        quiz_scores = []
        rates = []

        for s in qstudents:
            sid = s.get("studentId")
            pre_row = pretest.get(sid) or {}
            initial = pre_row.get("level") if pre_row.get("submitted") else ""
            if initial not in ("A", "B", "C"):
                initial = ""
                init_count["未测"] += 1
            else:
                init_count[initial] += 1
            done_n = 0
            stuck = ""
            for it in tasks:
                if sid in it["ids"]:
                    done_n += 1
                elif not stuck:
                    stuck = "%s · %s" % (it["lesson"], it["title"])
            rate = pct(done_n, n_task)
            if rate is not None:
                rates.append(rate)

            got_quiz = []
            for it in quizzes:
                sc = it["scores"].get(sid)
                if sc is not None:
                    got_quiz.append(sc / 6.0 * 100.0)
            lesson_avg = round(sum(got_quiz) / len(got_quiz), 1) if got_quiz else None
            qscore = num(s.get("score")) if s.get("submitted") else None
            if qscore is not None:
                quiz_scores.append(qscore)
            tier, reason = assign_tier(rate, qscore, lesson_avg, len(quizzes), len(got_quiz))
            tier_count[tier] += 1
            counts[tier] += 1
            people += 1

            flags = []
            for no in (6, 7):
                sec = seconds[no].get(sid)
                les_items = []
                for les in lessons:
                    if INSIGHT_LESSONS.get(les["id"]) != no:
                        continue
                    les_items = [it for it in les["items"] if it.get("kind") != "quiz"]
                if not les_items or sec is None:
                    continue
                all_done = all(sid in it["ids"] for it in les_items)
                if not all_done:
                    continue
                if sec == 0:
                    flags.append("第%d课探究显示完成，但学习时长是0，可能没记上时间，不因此改档" % no)
                elif sec < 180:
                    flags.append("第%d课探究显示完成，学习时长不到3分钟，请看是否代点或只点了提交，不因此改档" % no)
            if sid in dup:
                flags.append("单元小测答案与本班另有%d人完全相同，请看是否同伴依赖，本次未因此改档" % (dup[sid] - 1))
            if not flags:
                flags.append("无。课堂观察记录平台里没有，设备、缺勤、无效重复需要教师自己看")

            sec6 = seconds[6].get(sid)
            sec7 = seconds[7].get(sid)
            student_rows.append([
                cname,
                s.get("studentNo") or "",
                s.get("realName") or "",
                s.get("username") or "",
                initial or "未测",
                pre_row.get("totalScore") if pre_row.get("submitted") else "",
                n_task,
                done_n,
                "" if rate is None else rate,
                stuck or "纳入的探究都已完成",
                "" if lesson_avg is None else lesson_avg,
                len(got_quiz),
                len(quizzes),
                "" if qscore is None else int(qscore) if qscore == int(qscore) else qscore,
                s.get("gradeLevel") if s.get("submitted") else "未交",
                "" if sec6 is None else round(sec6 / 60.0, 1),
                "" if sec7 is None else round(sec7 / 60.0, 1),
                tier,
                shift_label(initial, tier),
                reason,
                "；".join(flags),
            ])

        class_rows.append([
            cname, len(qstudents),
            init_count["A"], init_count["B"], init_count["C"], init_count["未测"],
            tier_count["A"], tier_count["B"], tier_count["C"],
            len(quiz_scores),
            round(sum(quiz_scores) / len(quiz_scores), 1) if quiz_scores else "",
            round(sum(rates) / len(rates), 1) if rates else "",
            n_task,
        ])
        print("  人数 %d 建议 A%d B%d C%d" % (len(qstudents), tier_count["A"], tier_count["B"], tier_count["C"]))

    if os.path.isdir(OUT_DIR):
        for root, dirs, files in os.walk(OUT_DIR, topdown=False):
            for name in files:
                os.remove(os.path.join(root, name))
            for name in dirs:
                os.rmdir(os.path.join(root, name))
    os.makedirs(OUT_DIR)

    write_csv(
        os.path.join(OUT_DIR, "学生分档.csv"),
        ["班级", "学号", "姓名", "账号", "前测初档", "前测总分",
         "纳入探究数", "已完成探究", "探究完成率", "最先未完成",
         "课内小测均分", "课内小测已交", "课内小测纳入数",
         "单元小测分数", "单元小测卷面等级", "第6课时长分钟", "第7课时长分钟",
         "建议支架档", "相对初档", "分档依据", "请教师核对"],
        student_rows,
    )
    write_csv(
        os.path.join(OUT_DIR, "班级汇总.csv"),
        ["班级", "人数", "初档A", "初档B", "初档C", "未做前测",
         "建议A", "建议B", "建议C", "单元小测已交", "单元小测均分", "探究完成率平均", "纳入探究数"],
        class_rows,
    )
    write_csv(
        os.path.join(OUT_DIR, "纳入的探究.csv"),
        ["班级", "课", "探究", "全班已交人数", "是否纳入完成率"],
        activity_rows,
    )

    lines = []
    lines.append("# 六年级上册第一单元支架分档（2021级，不含5班）")
    lines.append("")
    lines.append("这是建议档，没有写回平台。5班按要求未分。")
    lines.append("")
    lines.append("前测只作初档，写在表里供对照，不决定这次的建议档。")
    lines.append("建议档看两件事：第一单元第1课到第7课里，本班大多数人做过的探究完成了多少；单元小测考得怎样。课内小测只在本班确实考过的课上参与核对。")
    lines.append("个人点了几层提示，现有接口没有按人给出，只有「当前档」上的人均次数，最高约 %.1f 层。当前档本身来自前测，不能再拿来解释完成质量，所以这次没有按提示次数升降。" % hint_max)
    lines.append("做完探究但单元小测仍然不高的，不进入少支架。学习时长只写在「请教师核对」里，不单独改档。平台没有课堂观察记录。")
    lines.append("")
    lines.append("## 建议档怎么定")
    lines.append("")
    lines.append("- A 少支架：单元小测 80 分及以上，纳入的探究完成不少于 75%，课内小测若考过则不能缺一大半，且已交的课内小测平均不低于 50%。")
    lines.append("- B 标准支架：单元小测 60 到 79 分且探究完成不少于 45%；或小测很高但探究没做够；或探究做完了但小测只有 40 到 59 分；或探究做完了但小测未交。")
    lines.append("- C 多支架：探究完成不到 45%；或单元小测低于 40 分；或小测 40 到 79 分但探究完成不到相应要求；或几乎没有学习记录。")
    lines.append("- 某一关全班提交不足 30% 的，视为这班基本没做，不纳入完成率。")
    lines.append("")
    lines.append("共 %d 人。建议 A %d 人，B %d 人，C %d 人。" % (people, counts["A"], counts["B"], counts["C"]))
    lines.append("")
    lines.append("## 班级")
    lines.append("")
    lines.append("| 班级 | 人数 | 初档A | 初档B | 初档C | 未测 | 建议A | 建议B | 建议C | 小测已交 | 小测均分 | 探究完成率 |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for r in class_rows:
        lines.append("| %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | %s |" % (
            r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7], r[8], r[9], r[10], r[11]))
    lines.append("")
    lines.append("学生姓名只在「学生分档.csv」。")
    with open(os.path.join(OUT_DIR, "分档说明.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    if os.path.isfile(OUT_ZIP):
        os.remove(OUT_ZIP)
    with zipfile.ZipFile(OUT_ZIP, "w", zipfile.ZIP_DEFLATED) as z:
        for name in os.listdir(OUT_DIR):
            z.write(os.path.join(OUT_DIR, name), name)
    print("人数 %d A %d B %d C %d" % (people, counts["A"], counts["B"], counts["C"]))
    print("写出 %s" % OUT_DIR)


if __name__ == "__main__":
    main()
