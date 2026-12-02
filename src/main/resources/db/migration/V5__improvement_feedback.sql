-- BE-12: consejo de mejora de la IA cuando el acierto de una respuesta queda bajo el umbral.
ALTER TABLE answers ADD COLUMN IF NOT EXISTS improvement_feedback text;
