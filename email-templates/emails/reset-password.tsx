import { Button, Link, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function ResetPassword() {
  return (
    <Layout preview="Elige una contraseña nueva para tu cuenta de Criteria">
      <Text style={styles.heading}>Restablece tu contraseña</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"},</Text>
      <Text style={styles.paragraph}>Recibimos una solicitud para cambiar la contraseña de tu cuenta.</Text>
      <Button href="{{actionUrl}}" style={styles.button}>
        Elegir una contraseña nueva
      </Button>
      <Text style={styles.small}>
        El enlace se puede usar una sola vez y vence en {"{{validity}}"}. Si el botón no funciona, copia esta dirección en tu
        navegador:
        <br />
        <Link href="{{actionUrl}}" style={styles.link}>
          {"{{actionUrl}}"}
        </Link>
      </Text>
      <Text style={styles.small}>Si no lo pediste, ignora este mensaje: tu contraseña actual sigue siendo la misma.</Text>
    </Layout>
  );
}
