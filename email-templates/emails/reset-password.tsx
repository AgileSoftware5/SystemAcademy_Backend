import { Button, Text } from "react-email";
import { Layout, LinkBox, styles } from "./_components/Layout";

export default function ResetPassword() {
  return (
    <Layout preview="Elige una contraseña nueva" badge="lock">
      <Text style={styles.heading}>Restablece tu contraseña</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"}. Pediste cambiar tu contraseña.</Text>
      <Button href="{{actionUrl}}" style={styles.button}>
        Elegir contraseña nueva
      </Button>
      <Text style={styles.small}>Sirve una sola vez y vence en {"{{validity}}"}.</Text>
      <LinkBox href="{{actionUrl}}" />
      <Text style={styles.small}>¿No fuiste tú? Ignóralo: tu contraseña sigue igual.</Text>
    </Layout>
  );
}
