import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function InstitutionValidated() {
  return (
    <Layout preview="Tu institución ya puede usar Criteria">
      <Text style={styles.heading}>Tu institución fue validada</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"},</Text>
      <Text style={styles.paragraph}>
        Validamos <strong>{"{{institutionName}}"}</strong>. Ya puedes entrar a Criteria, crear las cuentas de tus docentes y alumnos y
        organizar tus cursos.
      </Text>
      <Text style={styles.paragraph}>
        Para habilitar la calificación con inteligencia artificial, completa el plan y pago desde tu panel.
      </Text>
      <Button href="{{loginUrl}}" style={styles.button}>
        Entrar a Criteria
      </Button>
      <Text style={styles.small}>{"{{supportLine}}"}</Text>
    </Layout>
  );
}
