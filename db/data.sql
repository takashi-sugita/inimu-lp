-- 新規DBに一度だけ投入する。再起動時の再投入は行わない。
USE inimu_db;
SET NAMES utf8mb4;
SET time_zone = '+09:00';
START TRANSACTION;
INSERT INTO workshops (id, name, price, duration_minutes, fragrance_choices, selected_fragrances, take_home, location, active)
VALUES (1, '調香ワークショップ', 5500, 60, 12, 4, '香水10ml・選んだ香料4種類', 'inimu STORE 浅草店', TRUE);
INSERT INTO reservations (workshop_id, `date`, `time`, people, name, email, draft_token) VALUES
    (1, CURRENT_DATE + INTERVAL 1 DAY, '13:00:00', 1, 'サンプル1号', 'demo1@example.com', UUID()),
    (1, CURRENT_DATE + INTERVAL 2 DAY, '14:00:00', 2, 'サンプル2号', 'demo2@example.com', UUID()),
    (1, CURRENT_DATE + INTERVAL 3 DAY, '12:00:00', 3, 'サンプル3号', 'demo3@example.com', UUID()),
    (1, CURRENT_DATE + INTERVAL 4 DAY, '13:00:00', 5, 'サンプル4号', 'demo4@example.com', UUID()),
    (1, CURRENT_DATE + INTERVAL 5 DAY, '14:00:00', 10, 'サンプル5号', 'demo5@example.com', UUID());
COMMIT;
-- 管理者は後続のSecurity実装で環境変数を使って登録する。
