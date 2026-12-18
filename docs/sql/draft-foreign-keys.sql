-- MariaDB에서 애플리케이션 DB를 선택한 뒤 실행한다. 이 파일은 DDL을 직접 실행하지 않는다.
-- 두 연결이 모두 SET NULL이면 변경할 필요가 없다. 기존 제약 이름은 DB마다 다를 수 있다.
SHOW CREATE TABLE drafts;
SHOW CREATE TABLE draft_edit_previews;

SELECT k.COLUMN_NAME, k.CONSTRAINT_NAME, r.DELETE_RULE,
       CASE WHEN r.DELETE_RULE <> 'SET NULL' THEN
           CONCAT('ALTER TABLE `drafts` DROP FOREIGN KEY `', REPLACE(k.CONSTRAINT_NAME, '`', '``'),
                  '`, ADD FOREIGN KEY (`', k.COLUMN_NAME, '`) REFERENCES `', k.REFERENCED_TABLE_NAME,
                  '` (`id`) ON DELETE SET NULL ON UPDATE ', r.UPDATE_RULE, ';')
       END AS migration_sql
FROM information_schema.KEY_COLUMN_USAGE k
JOIN information_schema.REFERENTIAL_CONSTRAINTS r
  ON r.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA
 AND r.TABLE_NAME = k.TABLE_NAME
 AND r.CONSTRAINT_NAME = k.CONSTRAINT_NAME
WHERE k.TABLE_SCHEMA = DATABASE()
  AND k.TABLE_NAME = 'drafts'
  AND k.REFERENCED_TABLE_SCHEMA = DATABASE()
  AND k.REFERENCED_COLUMN_NAME = 'id'
  AND (k.COLUMN_NAME, k.REFERENCED_TABLE_NAME) IN (('original_post_id', 'posts'), ('category_id', 'categories'));

-- 결과가 두 행인지 확인한다. 누락된 외래 키가 있으면 SHOW CREATE TABLE 결과를 먼저 확인한다.
-- migration_sql이 있는 행은 생성된 ALTER 문을 검토한 뒤 적용하고 위 조회를 반복한다.
-- 게시글 카테고리(posts.category_id)의 삭제 제한과 초안 작성자 외래 키는 유지한다.


-- 1. comments.content 타입 확인 (이미 text인지 검증, DDL 미실행)
SELECT COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'comments'
  AND COLUMN_NAME = 'content';

-- 2. 구 DB가 varchar(255)이고 text가 아닐 때만 실행할 승격 DDL (현재 DB가 text면 불필요)
SELECT CASE
           WHEN COLUMN_TYPE <> 'text' THEN
               CONCAT('ALTER TABLE `comments` MODIFY COLUMN `content` TEXT ',
                      IF(IS_NULLABLE = 'NO', 'NOT NULL', 'NULL'), ';')
           END AS comment_migration_sql
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'comments'
  AND COLUMN_NAME = 'content';