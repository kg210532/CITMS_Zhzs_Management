-- =============================================================================
-- R2 批次 4-E / P1-9：状态流转矩阵按裁决 C-01 收窄
--   裁决内容（docs/acceptance_v1/R4_裁决纪要.md）：不允许跨级回退；
--   暂停(PAUSED)/搁置(SHELVED) 只能回到「挂起前的那个正向状态」。
--
-- ⚠️ 实测背景（决定了本脚本的作用边界）：
--   收窄前先全库检索 `citms_status_transition`，在 `com.ruoyi.citms` 里**零命中** ——
--   这张表此前**没有被任何代码读取**，原有 10 条 REVERSE 规则只是「数据上的说法」，
--   并无实际拦截能力（前端状态下拉框仍可选任意值）。
--   因此：本脚本负责「把配置表改成裁决要求的形状」，
--   真正的运行时拦截由同批新增的 `StatusTransitionGuard`（service 层）执行，
--   二者缺一不可 —— 只改表不生效，只改代码没有可查可关的配置源。
--
-- 变更内容：
--   ① 删除 PAUSED / SHELVED 指向各自 4 个正向状态的「跨级回退」规则（共 10 条）；
--   ② 每个挂起态保留**一条**回退边，`to_status = 'PREV'` 作为哨兵，
--      语义＝「回到 prev_status 记录的上一个正向状态」（由 Guard 解释，不落具体状态）；
--   ③ LAND 业务无挂起态，不新增任何行。
--
-- 幂等：可重复执行；DELETE 前先 SELECT 核对命中行数；INSERT 用 NOT EXISTS 防重。
-- 回滚：见文件末尾「回滚脚本」注释段（重建 10 条原规则）。
-- 用法：docker exec -i citms-mysql mysql -uroot -ppassword --default-character-set=utf8mb4 < sql/r4_03_transition_narrow.sql
-- =============================================================================

USE ry;

-- ---------- ① 变更前核对：现有 REVERSE 规则（预期 10 条）----------
SELECT '=== [变更前] REVERSE 规则 ===' AS step;
SELECT id, business_type, from_status, to_status, need_audit, is_allowed
FROM citms_status_transition
WHERE flow_direction = 'REVERSE' AND to_status <> 'PREV'
ORDER BY business_type, from_status, to_status;

SELECT '=== [变更前] 每个 from_status 的 REVERSE 行数（预期 PAUSED/SHELVED 各 4/4/1/1）===' AS step;
SELECT business_type, from_status, COUNT(*) AS reverse_cnt
FROM citms_status_transition
WHERE flow_direction = 'REVERSE' AND to_status <> 'PREV'
GROUP BY business_type, from_status
ORDER BY business_type, from_status;

-- ---------- ② 删除跨级回退规则（保留哨兵 PREV 行，便于重复执行）----------
DELETE FROM citms_status_transition
WHERE flow_direction = 'REVERSE'
  AND to_status <> 'PREV';

SELECT CONCAT('[DELETE] 已删除跨级回退规则 ', ROW_COUNT(), ' 条（预期 10）') AS step;

-- ---------- ③ 为每个挂起态补一条「回到上一正向状态」的哨兵规则（幂等）----------
INSERT INTO citms_status_transition
    (business_type, from_status, to_status, need_audit, flow_direction, is_allowed, create_time)
SELECT t.business_type, t.from_status, 'PREV', 0, 'REVERSE', 1, NOW()
FROM (
            SELECT 'INVESTMENT'   AS business_type, 'PAUSED'  AS from_status
  UNION ALL SELECT 'INVESTMENT',   'SHELVED'
  UNION ALL SELECT 'CONSTRUCTION', 'PAUSED'
  UNION ALL SELECT 'CONSTRUCTION', 'SHELVED'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM citms_status_transition s
    WHERE s.business_type = t.business_type
      AND s.from_status   = t.from_status
      AND s.flow_direction = 'REVERSE'
      AND s.to_status = 'PREV'
);

SELECT CONCAT('[INSERT] 本次新增哨兵规则 ', ROW_COUNT(), ' 条（重复执行时应为 0）') AS step;

-- ---------- ④ 变更后核验 ----------
SELECT '=== [变更后] REVERSE 规则（应只剩 PREV 哨兵行）===' AS step;
SELECT id, business_type, from_status, to_status, flow_direction, is_allowed
FROM citms_status_transition
WHERE flow_direction = 'REVERSE'
ORDER BY business_type, from_status;

SELECT '=== [变更后] 每个 from_status 的 REVERSE 行数（必须恒为 1）===' AS step;
SELECT business_type, from_status, COUNT(*) AS reverse_cnt
FROM citms_status_transition
WHERE flow_direction = 'REVERSE'
GROUP BY business_type, from_status
ORDER BY business_type, from_status;

SELECT '=== [变更后] 正向链路（未改动，供 PRD 10.1.16 反写对照）===' AS step;
SELECT business_type, from_status, to_status, need_audit, is_allowed
FROM citms_status_transition
WHERE flow_direction = 'FORWARD'
ORDER BY business_type, from_status, to_status;

-- =============================================================================
-- 回滚脚本（如需撤销本变更，手工执行以下语句；执行前先 SELECT 核对）
--
--   DELETE FROM citms_status_transition WHERE flow_direction='REVERSE' AND to_status='PREV';
--
--   INSERT INTO citms_status_transition
--       (business_type, from_status, to_status, need_audit, flow_direction, is_allowed, create_time)
--   SELECT * FROM (
--     SELECT 'INVESTMENT','PAUSED','IN_TALK',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','PAUSED','SIGNED',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','PAUSED','STARTED',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','PAUSED','PRODUCING',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','SHELVED','IN_TALK',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','SHELVED','SIGNED',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','SHELVED','STARTED',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'INVESTMENT','SHELVED','PRODUCING',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'CONSTRUCTION','PAUSED','IN_PROGRESS',0,'REVERSE',1,NOW() UNION ALL
--     SELECT 'CONSTRUCTION','SHELVED','IN_PROGRESS',0,'REVERSE',1,NOW()
--   ) x
--   WHERE NOT EXISTS (SELECT 1 FROM citms_status_transition s
--                     WHERE s.business_type=x.business_type AND s.from_status=x.from_status
--                       AND s.to_status=x.to_status AND s.flow_direction='REVERSE');
-- =============================================================================
