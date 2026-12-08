-- 六年级上册：把「第N课」的 sort_order 设为全册唯一课序号 N（1～18）
-- 第一单元小测单独排在第7课之后（sort_order=71），避免与课序号冲突。

-- 第1～18课：按课名中的 N 写入 sort_order
UPDATE course_lesson cl
INNER JOIN course_unit cu ON cl.unit_id = cu.id
INNER JOIN course_grade cg ON cu.grade_id = cg.id
SET cl.sort_order = CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(cl.title, '课', 1), '第', -1) AS UNSIGNED)
WHERE cg.name = '六年级上册'
  AND cg.textbook_type = 'MAIN'
  AND cl.title REGEXP '^第([1-9]|1[0-8])课';

-- 第一单元小测：排在第7课之后、第8课之前（目录仍按单元展示；单元内用 71）
UPDATE course_lesson cl
INNER JOIN course_unit cu ON cl.unit_id = cu.id
INNER JOIN course_grade cg ON cu.grade_id = cg.id
SET cl.sort_order = 71
WHERE cg.name = '六年级上册'
  AND cg.textbook_type = 'MAIN'
  AND cl.title LIKE '%第一单元小测%';

-- 核对
SELECT cl.id, cu.name AS unit_name, cl.sort_order, cl.title
FROM course_lesson cl
INNER JOIN course_unit cu ON cl.unit_id = cu.id
INNER JOIN course_grade cg ON cu.grade_id = cg.id
WHERE cg.name = '六年级上册' AND cg.textbook_type = 'MAIN'
ORDER BY cl.sort_order, cl.id;
