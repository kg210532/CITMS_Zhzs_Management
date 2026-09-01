-- P3 公告模块：为 citms_notice 增加数据权限列 dept_id/user_id 并回填
-- 与 invest/construct/land/tax 保持一致，供 @DataScope(deptAlias="i",userAlias="i") 过滤。
-- 归属口径：以发布人(publisher_id)部门为数据权限部门。

ALTER TABLE citms_notice
  ADD COLUMN dept_id BIGINT DEFAULT NULL COMMENT '数据权限:发布人部门ID' AFTER publisher_id,
  ADD COLUMN user_id BIGINT DEFAULT NULL COMMENT '数据权限:发布人用户ID' AFTER dept_id;

-- 回填：发布人部门 = 发布人所属部门；user_id = 发布人本人
UPDATE citms_notice n
  JOIN sys_user u ON n.publisher_id = u.user_id
  SET n.dept_id = u.dept_id, n.user_id = n.publisher_id
  WHERE n.is_deleted = 0 AND n.dept_id IS NULL;
