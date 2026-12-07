-- MariaDB 관리자 세션에서 실행. 비밀번호를 바꾸고 기존 서비스 DB와 분리하세요.
CREATE DATABASE IF NOT EXISTS reponote_crud_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'reponote_test'@'localhost' IDENTIFIED BY 'CHANGE_ME_LOCAL_ONLY';
GRANT ALL PRIVILEGES ON reponote_crud_test.* TO 'reponote_test'@'localhost';
-- Connect to reponote_crud_test as the application user, then run schema-ft2.sql once.
