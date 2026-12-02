import { Body, Column, Container, Head, Html, Img, Link, Preview, Row, Section, Text } from "react-email";
import type { CSSProperties, ReactNode } from "react";

export const colors = {
  ink: "#243655",
  accent: "#62669b",
  text: "#1f2937",
  muted: "#6b7280",
  border: "#e6e8f0",
  page: "#f4f5f9",
  panel: "#f4f5f9",
};

const font = "'Segoe UI', system-ui, -apple-system, Roboto, Helvetica, Arial, sans-serif";

export type Badge = "mail" | "lock" | "shield" | "building" | "ok" | "alert";

const assets = "{{assetsUrl}}/email";

export function Layout({ preview, badge, children }: { preview: string; badge: Badge; children: ReactNode }) {
  return (
    <Html lang="es">
      <Head>
        <meta name="color-scheme" content="light" />
        <meta name="supported-color-schemes" content="light" />
      </Head>
      <Preview>{preview}</Preview>
      <Body style={{ backgroundColor: colors.page, margin: 0, padding: "36px 12px", fontFamily: font }}>
        <Container style={{ maxWidth: "560px", margin: "0 auto" }}>
          <Section style={{ padding: "0 4px 20px" }}>
            <Img src={`${assets}/logo.png`} alt="Criteria" width="116" height="35" style={{ display: "block", border: 0 }} />
          </Section>
          <Section
            style={{
              backgroundColor: "#ffffff",
              border: `1px solid ${colors.border}`,
              borderTop: `4px solid ${colors.accent}`,
              borderRadius: "16px",
              padding: "36px 32px 32px",
            }}
          >
            <Img src={`${assets}/badge-${badge}.png`} alt="" width="56" height="56" style={{ display: "block", border: 0, margin: "0 0 20px" }} />
            {children}
          </Section>
          <Section style={{ padding: "20px 4px 0" }}>
            <Text style={{ margin: 0, fontSize: "12px", lineHeight: "18px", color: colors.muted }}>
              Criteria · Plataforma educativa
              <br />
              Mensaje automático.
            </Text>
          </Section>
        </Container>
      </Body>
    </Html>
  );
}

export function LinkBox({ href }: { href: string }) {
  return (
    <Section style={{ margin: "24px 0 0", backgroundColor: colors.panel, borderRadius: "10px", padding: "12px 14px" }}>
      <Text style={{ margin: "0 0 4px", fontSize: "12px", lineHeight: "18px", color: colors.muted }}>¿No funciona el botón? Copia este enlace:</Text>
      <Link href={href} style={{ fontSize: "12px", lineHeight: "18px", color: colors.ink, wordBreak: "break-all" }}>
        {href}
      </Link>
    </Section>
  );
}

export function Details({ rows }: { rows: [string, string][] }) {
  return (
    <Section style={{ margin: "0 0 24px", backgroundColor: colors.panel, borderRadius: "10px", padding: "6px 16px" }}>
      {rows.map(([label, value], i) => (
        <Row key={label} style={{ borderTop: i ? `1px solid ${colors.border}` : "none" }}>
          <Column style={{ width: "34%", padding: "10px 0", verticalAlign: "top", fontSize: "13px", color: colors.muted }}>{label}</Column>
          <Column style={{ padding: "10px 0", verticalAlign: "top", fontSize: "14px", fontWeight: 600, color: colors.text, wordBreak: "break-word" }}>
            {value}
          </Column>
        </Row>
      ))}
    </Section>
  );
}

export function Note({ label, children }: { label: string; children: ReactNode }) {
  return (
    <Section style={{ margin: "0 0 20px", backgroundColor: colors.panel, borderLeft: `4px solid ${colors.accent}`, borderRadius: "6px", padding: "12px 16px" }}>
      <Text style={{ margin: 0, fontSize: "14px", lineHeight: "22px", color: colors.text }}>
        <strong>{label}</strong> {children}
      </Text>
    </Section>
  );
}

const base: CSSProperties = { margin: "0 0 16px", fontSize: "15px", lineHeight: "24px", color: colors.text };

export const styles = {
  heading: { margin: "0 0 12px", fontSize: "24px", lineHeight: "30px", fontWeight: 700, letterSpacing: "-0.4px", color: colors.ink },
  paragraph: base,
  small: { margin: "20px 0 0", fontSize: "13px", lineHeight: "20px", color: colors.muted },
  button: {
    display: "block",
    backgroundColor: colors.ink,
    color: "#ffffff",
    fontSize: "15px",
    fontWeight: 600,
    lineHeight: "20px",
    textAlign: "center" as const,
    textDecoration: "none",
    padding: "14px 24px",
    borderRadius: "10px",
  },
};
