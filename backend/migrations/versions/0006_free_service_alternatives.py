"""Threat feed source registry and self-hosted push endpoints."""

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects import postgresql

revision = "0006_free_service_alternatives"
down_revision = "0005_business_persistence"
branch_labels = None
depends_on = None


def upgrade() -> None:
    # One row per feed (LLD "threat_sources"). Rows record what was imported and under
    # which licence; they are written by the importer, never by users.
    op.create_table(
        "threat_sources",
        sa.Column("id", sa.String(128), primary_key=True),
        sa.Column("name", sa.String(128), nullable=False),
        sa.Column("license_ref", sa.String(256), nullable=False),
        sa.Column("trust_tier", sa.String(32), nullable=False),
        sa.Column("enabled", sa.Boolean(), nullable=False),
        sa.Column("last_sync_at", sa.DateTime(timezone=True), nullable=True),
        sa.Column("last_status", sa.String(32), nullable=True),
        sa.Column("last_indicator_count", sa.Integer(), nullable=True),
    )

    op.create_table(
        "push_endpoints",
        sa.Column("id", postgresql.UUID(as_uuid=True), primary_key=True),
        sa.Column(
            "user_id",
            postgresql.UUID(as_uuid=True),
            sa.ForeignKey("users.id", ondelete="CASCADE"),
            nullable=False,
        ),
        sa.Column("endpoint", sa.String(512), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.UniqueConstraint("user_id", "endpoint", name="uq_push_endpoint"),
    )
    op.create_index("ix_push_endpoints_user", "push_endpoints", ["user_id"])
    op.execute("ALTER TABLE push_endpoints ENABLE ROW LEVEL SECURITY")
    op.execute(
        """
        CREATE POLICY push_endpoints_owner_isolation ON push_endpoints
        USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
        WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
        """
    )


def downgrade() -> None:
    op.execute("DROP POLICY IF EXISTS push_endpoints_owner_isolation ON push_endpoints")
    op.drop_index("ix_push_endpoints_user", table_name="push_endpoints")
    op.drop_table("push_endpoints")
    op.drop_table("threat_sources")
