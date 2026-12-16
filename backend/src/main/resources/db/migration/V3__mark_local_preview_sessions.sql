ALTER TABLE account_sessions
    ADD COLUMN local_preview BOOLEAN NOT NULL DEFAULT FALSE;
