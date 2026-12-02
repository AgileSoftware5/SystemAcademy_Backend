import { Text } from "react-email";
import { Layout, Note, styles } from "./_components/Layout";

export default function InstitutionRejected() {
  return (
    <Layout preview="No pudimos validar tu institución" badge="alert">
      <Text style={styles.heading}>No pudimos validar tu institución</Text>
      <Text style={styles.paragraph}>
        Hola {"{{fullName}}"}. Revisamos <strong>{"{{institutionName}}"}</strong> y por ahora no pudimos validarla.
      </Text>
      <Note label="Motivo:">{"{{reason}}"}</Note>
      <Text style={styles.paragraph}>No es definitivo: corrige lo indicado y la revisamos de nuevo.</Text>
      <Text style={styles.small}>{"{{supportLine}}"}</Text>
    </Layout>
  );
}
