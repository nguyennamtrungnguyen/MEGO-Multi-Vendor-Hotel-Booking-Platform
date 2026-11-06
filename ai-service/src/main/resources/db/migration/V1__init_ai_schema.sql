-- Enable pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- 1. Conversations table (long-term history metadata)
CREATE TABLE IF NOT EXISTS conversations (
    id VARCHAR(64) PRIMARY KEY,
    user_id BIGINT,
    session_id VARCHAR(128),
    title VARCHAR(255),
    role VARCHAR(32) DEFAULT 'GUEST',
    language VARCHAR(16) DEFAULT 'vi',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_conversations_user_id ON conversations(user_id);
CREATE INDEX IF NOT EXISTS idx_conversations_session_id ON conversations(session_id);

-- 2. Chat messages table (long-term message store in PostgreSQL)
CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGSERIAL PRIMARY KEY,
    conversation_id VARCHAR(64) NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    role VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_chat_messages_conv_created ON chat_messages(conversation_id, created_at ASC);

-- 3. Hotel vector chunks table (4 chunks per hotel + 768-dim pgvector + SHA-256 contentHash + minimal metadata)
CREATE TABLE IF NOT EXISTS hotel_vector_chunks (
    id BIGSERIAL PRIMARY KEY,
    hotel_id BIGINT NOT NULL,
    chunk_type VARCHAR(64) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    content_text TEXT NOT NULL,
    embedding vector(768) NOT NULL,
    hotel_name VARCHAR(255),
    hotel_slug VARCHAR(255),
    city VARCHAR(120),
    star_rating INT DEFAULT 5,
    min_price NUMERIC(15, 2),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_hotel_chunk_type UNIQUE (hotel_id, chunk_type)
);

CREATE INDEX IF NOT EXISTS idx_hotel_vector_chunks_hotel_id ON hotel_vector_chunks(hotel_id);
CREATE INDEX IF NOT EXISTS idx_hotel_vector_chunks_embedding_hnsw
    ON hotel_vector_chunks USING hnsw (embedding vector_cosine_ops);

-- 4. Processed events table (idempotent RabbitMQ consumer for HOTEL_CHANGED)
CREATE TABLE IF NOT EXISTS processed_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64),
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

