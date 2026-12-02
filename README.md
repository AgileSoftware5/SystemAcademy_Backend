# SystemAcademy_Backend

## Instituciones, puntajes y exámenes en papel (Sprint 7)

| Endpoint | Quién | Qué hace |
|---|---|---|
| `POST /api/v1/auth/register-institution` | público | Registra una institución y a su responsable (rol `INSTITUTION`); queda `PENDING`. |
| `GET /api/v1/admin/institutions?status=` | SUPERADMIN | Lista instituciones con el contacto del responsable. |
| `POST /api/v1/admin/institutions/{id}/validate` `{ruc}` | SUPERADMIN | Valida la institución y registra su RUC (11 dígitos, prefijo 10/15/16/17/20, único). |
| `POST /api/v1/admin/institutions/{id}/reject` `{reason}` | SUPERADMIN | Rechaza una institución pendiente. |
| `GET /api/v1/institution/me` | responsable | Estado de su institución. |
| `POST/GET /api/v1/institution/users` | responsable (validada) | Crea/lista docentes y alumnos (el alumno recibe `studentCode`). |
| `POST/GET /api/v1/institution/courses` | responsable (validada) | Crea cursos (materia + docente) y los lista. |
| `PUT /api/v1/institution/courses/{id}/teacher` | responsable | Asigna o cambia el docente. |
| `POST/GET /api/v1/institution/courses/{id}/students` | responsable | Matricula alumnos / lista matriculados. |
| `POST /api/v1/assessments/{id}/paper-submissions` (multipart `studentCode`, `file`) | docente | Examen en papel: transcribe, crea la entrega y la manda a calificar. |
| `GET /api/v1/submissions/{id}/paper-file` | docente | Descarga el escaneo original. |

* Las preguntas llevan `points`; al publicar deben sumar **exactamente 20** (evaluaciones anteriores sin puntaje se reparten en partes iguales).
* Las entregas devuelven `score` y `maxScore` (nota sobre 20), `paper`, y por respuesta `points`/`maxPoints`. El alumno los ve solo tras publicar resultados.
* Migración `V6__instituciones_puntajes_papel.sql`.


## Pago (simulado) de la institución y compuerta de la IA

- Una institución validada nace **No pagada** (`institutions.payment_status = UNPAID`, migración **V7**). El pago habilita la IA
  (calificación, reintentos y lectura de exámenes en papel); **crear docentes, alumnos y cursos no depende del pago**.
- `GET /api/v1/institution/payment` (estado e historial) y `POST /api/v1/institution/payment` con `{method: CARD|YAPE|TRANSFER, cardNumber?}`.
  Es un **simulador**: no cobra nada. Con `CARD` se envía un número de tarjeta de prueba válido (Luhn); `4242 4242 4242 4242` aprueba y
  uno que termine en `0002` se rechaza (402). El número **nunca se guarda**: solo los últimos 4 dígitos dentro de la referencia.
  Pagar dos veces → 409; una institución sin validar → 422.
- `POST /api/v1/admin/institutions/{id}/payment/enable` (solo ADMIN, con auditoría): pasa una institución validada de **No pagado** a **Pagado**.
- Sin pago: la entrega del alumno se guarda y **espera** (no se llama a la IA); reintentar la calificación y subir un examen en papel responden
  **402 `PAYMENT_REQUIRED`**. `GET /api/v1/assessments/{id}/ai-access` informa `{enabled, reason}`. Los cursos sin institución no están sujetos al pago.
- Al pagar o ser habilitada se publica `InstitutionPaidEvent` y, después del commit, se califican las entregas que esperaban.
