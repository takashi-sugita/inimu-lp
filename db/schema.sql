USE inimu_db;
SET time_zone = '+09:00';
ALTER DATABASE inimu_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE workshops (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    price INT NOT NULL CHECK (price >= 0),
    duration_minutes INT NOT NULL CHECK (duration_minutes >= 1),
    fragrance_choices INT NOT NULL CHECK (fragrance_choices >= 1),
    selected_fragrances INT NOT NULL,
    take_home VARCHAR(255) NOT NULL,
    location VARCHAR(150) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE CHECK (active IN (0, 1)),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_workshops_selected_fragrances CHECK (selected_fragrances >= 1 AND selected_fragrances <= fragrance_choices)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE reservations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    workshop_id BIGINT NOT NULL,
    `date` DATE NOT NULL,
    `time` TIME NOT NULL CHECK (`time` >= '00:00:00' AND `time` <= '23:59:00' AND SECOND(`time`) = 0),
    people INT NOT NULL CHECK (people BETWEEN 1 AND 10),
    name VARCHAR(80) NOT NULL,
    email VARCHAR(254) NOT NULL,
    draft_token CHAR(36) NOT NULL,
    version INT NOT NULL DEFAULT 0 CHECK (version >= 0),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_reservations_workshop FOREIGN KEY (workshop_id) REFERENCES workshops (id),
    CONSTRAINT uq_reservations_draft_token UNIQUE (draft_token),
    INDEX idx_reservations_workshop (workshop_id),
    INDEX idx_reservations_date_time (`date`, `time`),
    INDEX idx_reservations_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE admins (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) COLLATE utf8mb4_0900_as_cs NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) COLLATE utf8mb4_0900_as_cs NOT NULL DEFAULT 'ROLE_ADMIN' CHECK (role = 'ROLE_ADMIN'),
    enabled BOOLEAN NOT NULL DEFAULT TRUE CHECK (enabled IN (0, 1)),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_admins_username UNIQUE (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
