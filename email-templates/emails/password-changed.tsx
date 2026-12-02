import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function PasswordChanged() {
  return (
    <Layout preview="La contraseña de tu cuenta de Criteria se cambió">
      <Text style={styles.heading}>Tu contraseña cambió</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"},</Text>
      <Text style={styles.paragraph}>
        La contraseña de tu cuenta se cambió el {"{{changedAt}}"}. Por seguridad, cerramos las sesiones que tenías abiertas.
      </Text>
      <Text style={styles.paragraph}>Si fuiste tú, no necesitas hacer nada más.</Text>
      <Text style={styles.paragraph}>Si no reconoces este cambio, recupera el acceso ahora:</Text>
      <Button href="{{recoverUrl}}" style={styles.button}>
        Recuperar mi cuenta
      </Button>
    </Layout>
  );
}
