-- FT_Test2 only. Run once in the database selected by DB_URL, before starting the app.
-- Existing FT_team/coursework tables are not modified. Fail if these names already exist.
CREATE TABLE ft2_users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  github_id BIGINT NOT NULL UNIQUE,
  login VARCHAR(100) NOT NULL,
  nickname VARCHAR(100) NOT NULL,
  avatar_url VARCHAR(1000),
  profile_ready BOOLEAN NOT NULL DEFAULT FALSE,
  access_token TEXT NOT NULL,
  refresh_token TEXT,
  token_expires_at TIMESTAMP NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_projects (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(2000) NOT NULL,
  repository_url VARCHAR(300) NOT NULL,
  repo_name VARCHAR(300),
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT ft2_project_user_fk FOREIGN KEY(user_id) REFERENCES ft2_users(id),
  INDEX ft2_projects_owner_idx(user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_project_notes (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  content VARCHAR(2000) NOT NULL,
  CONSTRAINT ft2_note_project_fk FOREIGN KEY(project_id) REFERENCES ft2_projects(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_analysis_jobs (
  id VARCHAR(36) PRIMARY KEY,
  project_id BIGINT NOT NULL,
  status VARCHAR(30) NOT NULL,
  stage VARCHAR(40) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  sha VARCHAR(64),
  active_project BIGINT UNIQUE,
  claim_token VARCHAR(36),
  lease_until TIMESTAMP NULL,
  next_run TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  error_code VARCHAR(60),
  error_message TEXT,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  snapshot LONGTEXT,
  CONSTRAINT ft2_job_project_fk FOREIGN KEY(project_id) REFERENCES ft2_projects(id) ON DELETE CASCADE,
  INDEX ft2_jobs_queue_idx(status,next_run)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_analysis_sections (
  job_id VARCHAR(36) NOT NULL,
  section_key VARCHAR(30) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  attempts INT NOT NULL DEFAULT 0,
  payload LONGTEXT,
  error_message TEXT,
  next_run TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY(job_id,section_key),
  CONSTRAINT ft2_section_job_fk FOREIGN KEY(job_id) REFERENCES ft2_analysis_jobs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_project_analyses (
  id VARCHAR(36) PRIMARY KEY,
  project_id BIGINT NOT NULL,
  job_id VARCHAR(36) NOT NULL UNIQUE,
  commit_sha VARCHAR(64) NOT NULL,
  schema_version VARCHAR(20) NOT NULL,
  payload LONGTEXT NOT NULL,
  sources LONGTEXT NOT NULL,
  coverage LONGTEXT NOT NULL,
  languages LONGTEXT NOT NULL,
  complete BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT ft2_analysis_project_fk FOREIGN KEY(project_id) REFERENCES ft2_projects(id) ON DELETE CASCADE,
  CONSTRAINT ft2_analysis_job_fk FOREIGN KEY(job_id) REFERENCES ft2_analysis_jobs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_feature_writings (
  analysis_id VARCHAR(36) NOT NULL,
  feature_id VARCHAR(100) NOT NULL,
  body LONGTEXT,
  note LONGTEXT,
  revision BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY(analysis_id,feature_id),
  CONSTRAINT ft2_writing_analysis_fk FOREIGN KEY(analysis_id) REFERENCES ft2_project_analyses(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_images (
  id VARCHAR(36) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  project_id BIGINT,
  image_kind VARCHAR(20) NOT NULL,
  original_name VARCHAR(240) NOT NULL,
  content_type VARCHAR(50) NOT NULL,
  byte_size BIGINT NOT NULL,
  width_px INT NOT NULL,
  height_px INT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT ft2_image_user_fk FOREIGN KEY(user_id) REFERENCES ft2_users(id),
  CONSTRAINT ft2_image_project_fk FOREIGN KEY(project_id) REFERENCES ft2_projects(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ft2_image_contents (
  image_id VARCHAR(36) PRIMARY KEY,
  bytes LONGBLOB NOT NULL,
  CONSTRAINT ft2_content_image_fk FOREIGN KEY(image_id) REFERENCES ft2_images(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
