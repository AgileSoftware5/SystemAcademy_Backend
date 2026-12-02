import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function MfaChanged() {
  return (
    <Layout preview="Cambió la verificación en dos pasos" badge="shield">
      <Text style={styles.heading}>Cambió tu seguridad</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"}. {"{{changeText}}"}</Text>
      <Text style={styles.paragraph}>Fecha: {"{{changedAt}}"}.</Text>
      <Text style={styles.paragraph}>¿No fuiste tú? Cambia tu contraseña ahora.</Text>
      <Button href="{{recoverUrl}}" style={styles.button}>
        Proteger mi cuenta
      </Button>
    </Layout>
  );
}
