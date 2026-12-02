import { Button, Text } from "react-email";
import { Layout, LinkBox, styles } from "./_components/Layout";

export default function ActivateAccount() {
  return (
    <Layout preview="Crea tu contraseña para empezar" badge="mail">
      <Text style={styles.heading}>Activa tu cuenta</Text>
      <Text style={styles.paragraph}>
        Hola {"{{fullName}}"}. {"{{intro}}"} Crea tu contraseña para entrar.
      </Text>
      <Button href="{{actionUrl}}" style={styles.button}>
        Crear mi contraseña
      </Button>
      <Text style={styles.small}>El enlace es solo para ti y vence en {"{{validity}}"}.</Text>
      <LinkBox href="{{actionUrl}}" />
      <Text style={styles.small}>¿No esperabas este correo? Ignóralo.</Text>
    </Layout>
  );
}
