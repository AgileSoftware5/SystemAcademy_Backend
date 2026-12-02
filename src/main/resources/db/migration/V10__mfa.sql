CREATE TABLE public.mfa_credentials (
    user_id uuid NOT NULL,
    secret_encrypted text NOT NULL,
    enabled_at timestamp(6) with time zone,
    last_used_step bigint DEFAULT -1 NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT mfa_credentials_pkey PRIMARY KEY (user_id),
    CONSTRAINT mfa_credentials_user_fk FOREIGN KEY (user_id) REFERENCES public.users (id) ON DELETE CASCADE
);

CREATE TABLE public.mfa_recovery_codes (
    id uuid NOT NULL,
    user_id uuid NOT NULL,
    code_hash character(64) NOT NULL,
    used_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT mfa_recovery_codes_pkey PRIMARY KEY (id),
    CONSTRAINT mfa_recovery_codes_user_fk FOREIGN KEY (user_id) REFERENCES public.users (id) ON DELETE CASCADE,
    CONSTRAINT mfa_recovery_codes_unique UNIQUE (user_id, code_hash)
);

ALTER TABLE public.mfa_credentials ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.mfa_recovery_codes ENABLE ROW LEVEL SECURITY;
