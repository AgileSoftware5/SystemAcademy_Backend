-- V6: instituciones (alta + validación por el SUPERADMIN con RUC), cursos por materia, puntaje por pregunta
-- (la evaluación suma 20) y exámenes resueltos en papel (archivo escaneado + código de alumno).

ALTER TABLE public.users DROP CONSTRAINT users_role_check;
ALTER TABLE public.users ADD CONSTRAINT users_role_check
    CHECK (((role)::text = ANY ((ARRAY['ADMIN'::character varying, 'TEACHER'::character varying, 'STUDENT'::character varying, 'INSTITUTION'::character varying])::text[])));

CREATE TABLE public.institutions (
    id uuid NOT NULL,
    name character varying(200) NOT NULL,
    kind character varying(30) NOT NULL,
    address character varying(255),
    phone character varying(40),
    contact_email character varying(255),
    owner_user_id uuid NOT NULL,
    status character varying(20) NOT NULL,
    ruc character varying(11),
    rejection_reason character varying(255),
    created_at timestamp(6) with time zone DEFAULT now() NOT NULL,
    validated_at timestamp(6) with time zone,
    validated_by uuid,
    CONSTRAINT institutions_pkey PRIMARY KEY (id),
    CONSTRAINT institutions_status_check CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'VALIDATED'::character varying, 'REJECTED'::character varying])::text[]))),
    CONSTRAINT institutions_owner_unique UNIQUE (owner_user_id),
    CONSTRAINT institutions_ruc_unique UNIQUE (ruc)
);

-- Docentes y alumnos creados por una institución. student_code identifica al alumno en los exámenes en papel.
CREATE TABLE public.institution_members (
    user_id uuid NOT NULL,
    institution_id uuid NOT NULL,
    student_code character varying(30),
    created_at timestamp(6) with time zone DEFAULT now() NOT NULL,
    CONSTRAINT institution_members_pkey PRIMARY KEY (user_id),
    CONSTRAINT institution_members_code_unique UNIQUE (institution_id, student_code)
);
CREATE INDEX idx_institution_members_institution ON public.institution_members (institution_id);

ALTER TABLE public.courses ADD COLUMN institution_id uuid;
ALTER TABLE public.courses ADD COLUMN subject character varying(30);
CREATE INDEX idx_courses_institution ON public.courses (institution_id);

-- Puntaje de cada pregunta; null en evaluaciones anteriores (se reparte en partes iguales sobre 20).
ALTER TABLE public.questions ADD COLUMN points numeric(5,2);

-- Examen resuelto en papel: el archivo original queda guardado para que el docente verifique la transcripción.
CREATE TABLE public.paper_files (
    submission_id uuid NOT NULL,
    file_name character varying(255) NOT NULL,
    content_type character varying(100) NOT NULL,
    data bytea NOT NULL,
    uploaded_by uuid NOT NULL,
    created_at timestamp(6) with time zone DEFAULT now() NOT NULL,
    CONSTRAINT paper_files_pkey PRIMARY KEY (submission_id)
);

ALTER TABLE public.institutions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.institution_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.paper_files ENABLE ROW LEVEL SECURITY;
