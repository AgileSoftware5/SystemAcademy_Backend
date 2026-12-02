import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function MfaChanged() {
  return (
    <Layout preview="Cambió la verificación en dos pasos de tu cuenta">
      <Text style={styles.heading}>Cambió la seguridad de tu cuenta</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"},</Text>
      <Text style={styles.paragraph}>{"{{changeText}}"}</Text>
      <Text style={styles.paragraph}>Fecha del cambio: {"{{changedAt}}"}.</Text>
      <Text style={styles.paragraph}>Si no fuiste tú, cambia tu contraseña ahora:</Text>
      <Button href="{{recoverUrl}}" style={styles.button}>
        Proteger mi cuenta
      </Button>
    </Layout>
  );
}
