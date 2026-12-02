import { Body, Container, Head, Html, Preview, Section, Text } from "react-email";
import type { ReactNode } from "react";

export const colors = {
  ink: "#243655",
  accent: "#62669b",
  text: "#111827",
  muted: "#6b7280",
  border: "#e5e7eb",
  page: "#f8fafc",
};

const font = "system-ui, -apple-system, 'Segoe UI', Roboto, Arial, sans-serif";

export function Layout({ preview, children }: { preview: string; children: ReactNode }) {
  return (
    <Html lang="es">
      <Head />
      <Preview>{preview}</Preview>
      <Body style={{ backgroundColor: colors.page, margin: 0, padding: "32px 12px", fontFamily: font }}>
        <Container style={{ maxWidth: "560px", margin: "0 auto" }}>
          <Text style={{ margin: "0 0 16px", fontSize: "24px", fontWeight: 700, letterSpacing: "-0.5px", color: colors.ink }}>
            criteria<span style={{ color: colors.accent }}>.</span>
          </Text>
          <Section
            style={{
              backgroundColor: "#ffffff",
              border: `1px solid ${colors.border}`,
              borderRadius: "12px",
              padding: "32px",
            }}
          >
            {children}
          </Section>
          <Text style={{ margin: "16px 4px 0", fontSize: "12px", lineHeight: "18px", color: colors.muted }}>
            Mensaje automático de la plataforma educativa Criteria.
          </Text>
        </Container>
      </Body>
    </Html>
  );
}

export const styles = {
  heading: { margin: "0 0 16px", fontSize: "22px", lineHeight: "28px", fontWeight: 700, color: colors.ink },
  paragraph: { margin: "0 0 16px", fontSize: "16px", lineHeight: "24px", color: colors.text },
  small: { margin: "24px 0 0", fontSize: "13px", lineHeight: "20px", color: colors.muted },
  button: {
    display: "inline-block",
    backgroundColor: colors.ink,
    color: "#ffffff",
    fontSize: "16px",
    fontWeight: 600,
    lineHeight: "20px",
    textDecoration: "none",
    padding: "14px 28px",
    borderRadius: "8px",
  },
  link: { color: colors.ink, wordBreak: "break-all" as const },
};
