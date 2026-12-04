-- RoadFlow V3 — auth verification & approval (v1.2)
-- Adds email-verification + admin-approval state to users, plus token
-- storage for email verification and password reset.
--
-- DESIGN CHOICE: tokens live as columns on `users` (not a separate
-- user_tokens table). There is at most one live verification token and one
-- live reset token per user, so a separate table would add a join and a
-- cleanup job for no benefit. Tokens are stored as SHA-256 hashes (see
-- AuthService), never the raw token, and are cleared on use/expiry.
--   verification_token / verification_token_expiry : 24h email-verify link
--   reset_token / reset_token_expiry               : 1h password-reset link
--
-- Seeded users (V2) are backfilled as verified + approved so all 8 demo
-- accounts keep working with no verification/approval step. New
-- registrations default to email_verified=FALSE, approval_status='PENDING'
-- (see AuthService.register).

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS approval_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    ADD COLUMN IF NOT EXISTS approved_by BIGINT REFERENCES users(id),
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS verification_token VARCHAR(255),
    ADD COLUMN IF NOT EXISTS verification_token_expiry TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS reset_token VARCHAR(255),
    ADD COLUMN IF NOT EXISTS reset_token_expiry TIMESTAMPTZ;

-- Seeded (V2) accounts stay fully active: verified + admin-approved.
UPDATE users SET email_verified = TRUE, approval_status = 'APPROVED'
WHERE email_verified = FALSE OR approval_status <> 'APPROVED';

CREATE INDEX IF NOT EXISTS idx_users_verification_token ON users(verification_token);
CREATE INDEX IF NOT EXISTS idx_users_reset_token ON users(reset_token);
CREATE INDEX IF NOT EXISTS idx_users_approval_status ON users(approval_status);
