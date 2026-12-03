"""Add metadata and vector search support for approved knowledge sources."""

import sqlalchemy as sa
from alembic import op
from pgvector.sqlalchemy import Vector

revision = "0004_local_rag"
down_revision = "0003_security_lifecycle"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column(
        "knowledge_documents",
        sa.Column("title", sa.String(256), nullable=False, server_default=""),
    )
    op.add_column(
        "knowledge_documents",
        sa.Column("license", sa.String(128), nullable=False, server_default="unknown"),
    )
    op.add_column(
        "knowledge_documents",
        sa.Column("attribution", sa.String(512), nullable=False, server_default=""),
    )
    op.add_column(
        "knowledge_documents",
        sa.Column("approved", sa.Boolean(), nullable=False, server_default=sa.false()),
    )
    op.add_column(
        "knowledge_documents",
        sa.Column(
            "created_at",
            sa.DateTime(timezone=True),
            nullable=False,
            server_default=sa.func.now(),
        ),
    )
    op.add_column(
        "document_chunks",
        sa.Column("embedding_vector", Vector(384), nullable=True),
    )
    op.execute(
        "UPDATE document_chunks SET search_vector = to_tsvector('simple', text) "
        "WHERE search_vector IS NULL"
    )
    op.create_index(
        "ix_document_chunks_search_vector",
        "document_chunks",
        ["search_vector"],
        postgresql_using="gin",
    )
    op.create_index(
        "ix_document_chunks_embedding_hnsw",
        "document_chunks",
        ["embedding_vector"],
        postgresql_using="hnsw",
        postgresql_ops={"embedding_vector": "vector_cosine_ops"},
    )
    op.alter_column("knowledge_documents", "title", server_default=None)
    op.alter_column("knowledge_documents", "license", server_default=None)
    op.alter_column("knowledge_documents", "attribution", server_default=None)
    op.alter_column("knowledge_documents", "approved", server_default=None)
    op.alter_column("knowledge_documents", "created_at", server_default=None)


def downgrade() -> None:
    op.drop_index("ix_document_chunks_embedding_hnsw", table_name="document_chunks")
    op.drop_index("ix_document_chunks_search_vector", table_name="document_chunks")
    op.drop_column("document_chunks", "embedding_vector")
    op.drop_column("knowledge_documents", "created_at")
    op.drop_column("knowledge_documents", "approved")
    op.drop_column("knowledge_documents", "attribution")
    op.drop_column("knowledge_documents", "license")
    op.drop_column("knowledge_documents", "title")
