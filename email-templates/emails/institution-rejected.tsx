import { Text } from "react-email";
import { Layout, colors, styles } from "./_components/Layout";

export default function InstitutionRejected() {
  return (
    <Layout preview="No pudimos validar el registro de tu institución">
      <Text style={styles.heading}>No pudimos validar tu institución</Text>
      <Text style={styles.paragraph}>Hola {"{{fullName}}"},</Text>
      <Text style={styles.paragraph}>
        Revisamos el registro de <strong>{"{{institutionName}}"}</strong> y por ahora no pudimos validarlo.
      </Text>
      <Text
        style={{
          ...styles.paragraph,
          borderLeft: `4px solid ${colors.accent}`,
          backgroundColor: colors.page,
          padding: "12px 16px",
          margin: "0 0 16px",
        }}
      >
        <strong>Motivo:</strong> {"{{reason}}"}
      </Text>
      <Text style={styles.paragraph}>
        Esto no es definitivo: si corriges lo indicado o necesitas aclarar algo, podemos revisar tu solicitud de nuevo.
      </Text>
      <Text style={styles.small}>{"{{supportLine}}"}</Text>
    </Layout>
  );
}
