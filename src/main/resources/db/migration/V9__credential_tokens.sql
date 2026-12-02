ALTER TABLE public.users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE public.users ADD COLUMN password_changed_at timestamp(6) with time zone;

ALTER TABLE public.users DROP CONSTRAINT users_status_check;
ALTER TABLE public.users ADD CONSTRAINT users_status_check
    CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'SUSPENDED'::character varying, 'PENDING_ACTIVATION'::character varying])::text[])));
ALTER TABLE public.users ADD CONSTRAINT users_active_has_password_check
    CHECK (status <> 'ACTIVE' OR password_hash IS NOT NULL);

CREATE TABLE public.credential_tokens (
    id uuid NOT NULL,
    user_id uuid NOT NULL,
    purpose character varying(20) NOT NULL,
    token_hash character(64) NOT NULL,
    expires_at timestamp(6) with time zone NOT NULL,
    used_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT credential_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT credential_tokens_hash_unique UNIQUE (token_hash),
    CONSTRAINT credential_tokens_user_fk FOREIGN KEY (user_id) REFERENCES public.users (id) ON DELETE CASCADE,
    CONSTRAINT credential_tokens_purpose_check CHECK (((purpose)::text = ANY ((ARRAY['ACTIVATION'::character varying, 'PASSWORD_RESET'::character varying])::text[])))
);

CREATE INDEX idx_credential_tokens_user_purpose ON public.credential_tokens (user_id, purpose, created_at DESC);

ALTER TABLE public.credential_tokens ENABLE ROW LEVEL SECURITY;
