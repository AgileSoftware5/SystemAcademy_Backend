import { mkdir, readFile, writeFile } from "node:fs/promises";
import { join, resolve } from "node:path";
import sharp from "sharp";

const [brandDir, iconsDir, outDir] = process.argv.slice(2).map((p) => resolve(p));
const ACCENT = "#62669b";
const TINT = "#eceef8";
const BADGES = { mail: "mail", lock: "lock", shield: "shield-check", building: "building", ok: "circle-check", alert: "circle-alert" };

await mkdir(outDir, { recursive: true });

const logo = await readFile(join(brandDir, "criteria-logo.svg"));
await sharp(logo, { density: 300 }).resize({ width: 480 }).png({ compressionLevel: 9 }).toFile(join(outDir, "logo.png"));

for (const [name, icon] of Object.entries(BADGES)) {
  const svg = (await readFile(join(iconsDir, `${icon}.svg`), "utf8"))
    .replace(/<svg[^>]*>/, "")
    .replace("</svg>", "")
    .replace(/stroke="#000"/g, `stroke="${ACCENT}"`)
    .replace(/currentColor/g, ACCENT);
  const body = `<svg xmlns="http://www.w3.org/2000/svg" width="128" height="128" viewBox="0 0 128 128">
  <circle cx="64" cy="64" r="64" fill="${TINT}"/>
  <g transform="translate(36 36) scale(2.3333)" fill="none" stroke="${ACCENT}" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round">${svg}</g>
</svg>`;
  await sharp(Buffer.from(body)).png({ compressionLevel: 9 }).toFile(join(outDir, `badge-${name}.png`));
}
await writeFile(join(outDir, ".gitkeep"), "");
