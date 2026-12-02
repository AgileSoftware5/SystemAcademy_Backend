-- V7: pago (simulado) de las instituciones. El pago habilita la IA (calificación y lectura de exámenes en papel);
-- crear usuarios y cursos no depende del pago. El administrador puede pasar una institución de UNPAID a PAID.

ALTER TABLE public.institutions ADD COLUMN payment_status character varying(10) DEFAULT 'UNPAID' NOT NULL;
ALTER TABLE public.institutions ADD COLUMN paid_at timestamp(6) with time zone;
ALTER TABLE public.institutions ADD CONSTRAINT institutions_payment_status_check
    CHECK (((payment_status)::text = ANY ((ARRAY['UNPAID'::character varying, 'PAID'::character varying])::text[])));

-- Historial de intentos de pago. Nunca se guarda el número de tarjeta: solo los últimos 4 dígitos dentro de reference.
CREATE TABLE public.institution_payments (
    id uuid NOT NULL,
    institution_id uuid NOT NULL,
    method character varying(20) NOT NULL,
    amount numeric(10,2) NOT NULL,
    currency character varying(3) NOT NULL,
    status character varying(20) NOT NULL,
    reference character varying(60) NOT NULL,
    created_at timestamp(6) with time zone DEFAULT now() NOT NULL,
    created_by uuid NOT NULL,
    CONSTRAINT institution_payments_pkey PRIMARY KEY (id),
    CONSTRAINT institution_payments_status_check CHECK (((status)::text = ANY ((ARRAY['APPROVED'::character varying, 'DECLINED'::character varying, 'ENABLED_BY_ADMIN'::character varying])::text[]))),
    CONSTRAINT institution_payments_institution_fk FOREIGN KEY (institution_id) REFERENCES public.institutions(id)
);
CREATE INDEX institution_payments_institution_idx ON public.institution_payments (institution_id, created_at DESC);
ALTER TABLE public.institution_payments ENABLE ROW LEVEL SECURITY;
