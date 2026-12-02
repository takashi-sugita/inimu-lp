USE inimu_db;
SET NAMES utf8mb4;
SET time_zone = '+09:00';
INSERT INTO workshops (id, name, price, duration_minutes, fragrance_choices, selected_fragrances, take_home, location, active)
VALUES (1, '調香ワークショップ', 5500, 60, 12, 4, '香水10ml・選んだ香料4種類', 'inimu STORE 浅草店', TRUE);
-- 専用の一時DBにのみ100件を作成する。開発DBには適用しない。
INSERT INTO reservations (workshop_id, `date`, `time`, people, name, email, draft_token)
SELECT 1, CURRENT_DATE + INTERVAL (1 + a.n) DAY, '13:00:00', 1 + MOD(b.n, 10),
       CONCAT('性能確認', a.n * 10 + b.n), CONCAT('performance', a.n * 10 + b.n, '@example.com'), UUID()
FROM (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
CROSS JOIN (SELECT 0 n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b;
