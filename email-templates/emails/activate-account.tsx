import { Button, Link, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function ActivateAccount() {
  return (
    <Layout preview="Crea tu contraseña para empezar a usar Criteria">
      <Text style={styles.heading}>Activa tu cuenta</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"},</Text>
      <Text style={styles.paragraph}>{"{{intro}}"} Para empezar, crea tu contraseña.</Text>
      <Button href="{{actionUrl}}" style={styles.button}>
        Crear mi contraseña
      </Button>
      <Text style={styles.small}>
        El enlace es personal y vence en {"{{validity}}"}. Si el botón no funciona, copia esta dirección en tu navegador:
        <br />
        <Link href="{{actionUrl}}" style={styles.link}>
          {"{{actionUrl}}"}
        </Link>
      </Text>
      <Text style={styles.small}>Si no esperabas este correo, puedes ignorarlo: nadie podrá entrar sin tu contraseña.</Text>
    </Layout>
  );
}
