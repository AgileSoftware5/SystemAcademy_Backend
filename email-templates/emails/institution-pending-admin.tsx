import { Button, Text } from "react-email";
import { Layout, styles } from "./_components/Layout";

export default function InstitutionPendingAdmin() {
  return (
    <Layout preview="Una institución espera tu validación">
      <Text style={styles.heading}>Nueva institución pendiente</Text>
      <Text style={styles.paragraph}>Se registró una institución y espera tu validación.</Text>
      <Text style={{ ...styles.paragraph, margin: "0 0 4px" }}>
        <strong>Institución:</strong> {"{{institutionName}}"}
      </Text>
      <Text style={{ ...styles.paragraph, margin: "0 0 4px" }}>
        <strong>Tipo:</strong> {"{{kind}}"}
      </Text>
      <Text style={{ ...styles.paragraph, margin: "0 0 4px" }}>
        <strong>Responsable:</strong> {"{{ownerFullName}}"}
      </Text>
      <Text style={{ ...styles.paragraph, margin: "0 0 20px" }}>
        <strong>Correo:</strong> {"{{ownerEmail}}"}
      </Text>
      <Button href="{{reviewUrl}}" style={styles.button}>
        Revisar solicitud
      </Button>
      <Text style={styles.small}>Coordina con la institución y registra su RUC para validarla.</Text>
    </Layout>
  );
}
