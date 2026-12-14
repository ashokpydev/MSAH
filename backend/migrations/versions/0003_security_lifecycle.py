"""Add row-level isolation, lifecycle tombstones and audit retention metadata."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects import postgresql

revision = "0003_security_lifecycle"
down_revision = "0002_application_schema"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "audit_logs",
        sa.Column("id", postgresql.UUID(as_uuid=True), primary_key=True),
        sa.Column("actor_id", postgresql.UUID(as_uuid=True), nullable=True),
        sa.Column("action", sa.String(64), nullable=False),
        sa.Column("resource_type", sa.String(64), nullable=False),
        sa.Column("resource_id", postgresql.UUID(as_uuid=True), nullable=True),
        sa.Column("request_id", sa.String(36), nullable=True),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_audit_logs_created", "audit_logs", ["created_at"])

    op.create_table(
        "deletion_tombstones",
        sa.Column("id", postgresql.UUID(as_uuid=True), primary_key=True),
        sa.Column("user_id", postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("deleted_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("retention_until", sa.DateTime(timezone=True), nullable=False),
        sa.Column("scope", sa.String(64), nullable=False),
        sa.UniqueConstraint("user_id", "scope", name="uq_deletion_tombstone"),
    )

    op.create_table(
        "retention_policies",
        sa.Column("id", postgresql.UUID(as_uuid=True), primary_key=True),
        sa.Column("resource_type", sa.String(64), nullable=False, unique=True),
        sa.Column("retention_days", sa.Integer(), nullable=False),
        sa.CheckConstraint("retention_days >= 1", name="ck_retention_positive"),
    )
    op.execute(
        """
        INSERT INTO retention_policies (id, resource_type, retention_days)
        VALUES
        ('00000000-0000-0000-0000-000000000101', 'investigations', 30),
        ('00000000-0000-0000-0000-000000000102', 'chat_messages', 30),
        ('00000000-0000-0000-0000-000000000103', 'incident_evidence', 90),
        ('00000000-0000-0000-0000-000000000104', 'audit_logs', 180)
        ON CONFLICT (resource_type) DO NOTHING
        """
    )

    for table in (
        "devices",
        "user_consents",
        "investigations",
        "incidents",
        "chat_sessions",
        "spam_reports",
    ):
        op.execute(f"ALTER TABLE {table} ENABLE ROW LEVEL SECURITY")
        op.execute(
            f"""
            CREATE POLICY {table}_owner_isolation ON {table}
            USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
            WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
            """
        )

    op.execute("ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY")
    op.execute(
        """
        CREATE POLICY audit_append_only ON audit_logs
        FOR SELECT USING (
            NULLIF(current_setting('app.is_admin', true), '') = 'true'
        )
        """
    )


def downgrade() -> None:
    op.execute("DROP POLICY IF EXISTS audit_append_only ON audit_logs")
    op.execute("ALTER TABLE audit_logs DISABLE ROW LEVEL SECURITY")
    for table in (
        "devices",
        "user_consents",
        "investigations",
        "incidents",
        "chat_sessions",
        "spam_reports",
    ):
        op.execute(f"DROP POLICY IF EXISTS {table}_owner_isolation ON {table}")
        op.execute(f"ALTER TABLE {table} DISABLE ROW LEVEL SECURITY")
    op.drop_table("retention_policies")
    op.drop_table("deletion_tombstones")
    op.execute("DROP INDEX IF EXISTS ix_audit_logs_created")
    op.drop_table("audit_logs")
