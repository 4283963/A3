CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE IF NOT EXISTS tasks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    file_name VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    chunk_index INTEGER NOT NULL,
    total_chunks INTEGER NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    error_message TEXT
);

CREATE INDEX IF NOT EXISTS idx_tasks_status ON tasks(status);
CREATE INDEX IF NOT EXISTS idx_tasks_created_at ON tasks(created_at);

CREATE TABLE IF NOT EXISTS vcf_records (
    id BIGSERIAL PRIMARY KEY,
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    chrom VARCHAR(50) NOT NULL,
    pos BIGINT NOT NULL,
    id VARCHAR(255),
    ref VARCHAR(500) NOT NULL,
    alt VARCHAR(500) NOT NULL,
    qual NUMERIC,
    filter VARCHAR(100),
    info TEXT,
    format VARCHAR(255),
    sample_data TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_vcf_task_id ON vcf_records(task_id);
CREATE INDEX IF NOT EXISTS idx_vcf_chrom_pos ON vcf_records(chrom, pos);
CREATE INDEX IF NOT EXISTS idx_vcf_created_at ON vcf_records(created_at);

CREATE TABLE IF NOT EXISTS task_results (
    task_id UUID PRIMARY KEY REFERENCES tasks(id) ON DELETE CASCADE,
    total_variants INTEGER NOT NULL DEFAULT 0,
    snp_count INTEGER NOT NULL DEFAULT 0,
    indel_count INTEGER NOT NULL DEFAULT 0,
    quality_score NUMERIC,
    aggregated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_task_results_aggregated_at ON task_results(aggregated_at);
