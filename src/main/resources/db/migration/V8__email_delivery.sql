CREATE TABLE public.email_delivery (
    id uuid NOT NULL,
    template character varying(40) NOT NULL,
    recipient character varying(255) NOT NULL,
    idempotency_key character varying(256) NOT NULL,
    status character varying(12) NOT NULL,
    provider_id character varying(64),
    detail character varying(255),
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT email_delivery_pkey PRIMARY KEY (id),
    CONSTRAINT email_delivery_status_check CHECK (((status)::text = ANY ((ARRAY['SENT'::character varying, 'SUPPRESSED'::character varying, 'FAILED'::character varying])::text[])))
);

CREATE INDEX idx_email_delivery_created_at ON public.email_delivery (created_at DESC);
CREATE INDEX idx_email_delivery_recipient ON public.email_delivery (recipient);

ALTER TABLE public.email_delivery ENABLE ROW LEVEL SECURITY;
