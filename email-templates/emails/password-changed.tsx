import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function PasswordChanged() {
  return (
    <Layout preview="Tu contraseña se cambió" badge="shield">
      <Text style={styles.heading}>Tu contraseña cambió</Text>
      <Text style={styles.paragraph}>
        Hola {"{{fullName}}"}. Se cambió el {"{{changedAt}}"} y cerramos tus sesiones abiertas.
      </Text>
      <Text style={styles.paragraph}>Si fuiste tú, no hagas nada. Si no, recupera tu cuenta ahora.</Text>
      <Button href="{{recoverUrl}}" style={styles.button}>
        Recuperar mi cuenta
      </Button>
    </Layout>
  );
}
