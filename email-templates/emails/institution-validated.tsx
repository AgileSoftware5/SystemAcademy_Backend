import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function InstitutionValidated() {
  return (
    <Layout preview="Tu institución ya puede usar Criteria" badge="ok">
      <Text style={styles.heading}>Tu institución fue validada</Text>
      <Text style={styles.paragraph}>
        Hola {"{{fullName}}"}. <strong>{"{{institutionName}}"}</strong> ya puede usar Criteria: crea cuentas, organiza cursos y activa la
        calificación con IA desde tu panel.
      </Text>
      <Button href="{{loginUrl}}" style={styles.button}>
        Entrar a Criteria
      </Button>
      <Text style={styles.small}>{"{{supportLine}}"}</Text>
    </Layout>
  );
}
