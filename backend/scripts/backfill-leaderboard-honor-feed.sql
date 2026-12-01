BEGIN;
SET LOCAL client_encoding TO 'UTF8';

WITH honor_events AS (
    SELECT f.id,
           CASE
               WHEN p.content LIKE '%[VINH DANH TOP BẢNG XẾP HẠNG HỌC KỲ - THÁNG %' THEN 'MONTHLY'
               WHEN p.content LIKE '%[VINH DANH CHUNG CUỘC - BẢNG XẾP HẠNG %' THEN 'SEMESTER_END'
           END AS period
    FROM activity_feeds f
    JOIN posts p ON p.id = f.target_id
    WHERE f.action_type = 'CREATED_POST'
      AND f.target_type = 'POST'
      AND f.user_id IS NULL
      AND p.post_type = 'LEADERBOARD_HONOR'
      AND p.poster_id IS NULL
)
UPDATE activity_feeds f
SET action_type = 'LEADERBOARD_HONOR_PUBLISHED',
    meta_data = CASE WHEN jsonb_typeof(f.meta_data) = 'object' THEN f.meta_data ELSE '{}'::jsonb END
        || jsonb_build_object('period', h.period)
FROM honor_events h
WHERE f.id = h.id
  AND f.action_type = 'CREATED_POST'
  AND h.period IS NOT NULL
RETURNING f.id AS feed_id, f.target_id AS post_id, f.meta_data ->> 'period' AS period;

UPDATE posts
SET content = replace(replace(content, ' ' || U&'\+01FA99', ''), U&'\+01FA99', ''),
    version = version + 1
WHERE post_type = 'LEADERBOARD_HONOR'
  AND poster_id IS NULL
  AND strpos(content, U&'\+01FA99') > 0
RETURNING id AS post_id;

COMMIT;

-- Existing events whose period could not be inferred from the generated heading.
SELECT f.id AS feed_id, f.target_id AS post_id
FROM activity_feeds f
JOIN posts p ON p.id = f.target_id
WHERE f.action_type = 'CREATED_POST'
  AND f.target_type = 'POST'
  AND f.user_id IS NULL
  AND p.post_type = 'LEADERBOARD_HONOR'
  AND p.poster_id IS NULL;
