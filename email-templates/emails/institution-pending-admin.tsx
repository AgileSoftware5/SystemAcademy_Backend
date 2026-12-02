import { Button, Text } from "react-email";
import { Details, Layout, styles } from "./_components/Layout";

export default function InstitutionPendingAdmin() {
  return (
    <Layout preview="Una institución espera tu validación" badge="building">
      <Text style={styles.heading}>Nueva institución pendiente</Text>
      <Text style={styles.paragraph}>Espera tu validación.</Text>
      <Details
        rows={[
          ["Institución", "{{institutionName}}"],
          ["Tipo", "{{kind}}"],
          ["Responsable", "{{ownerFullName}}"],
          ["Correo", "{{ownerEmail}}"],
        ]}
      />
      <Button href="{{reviewUrl}}" style={styles.button}>
        Revisar solicitud
      </Button>
      <Text style={styles.small}>Coordina con ellos y registra su RUC para validarla.</Text>
    </Layout>
  );
}
