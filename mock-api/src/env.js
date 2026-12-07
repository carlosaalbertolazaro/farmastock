import { existsSync, readFileSync } from "node:fs";

/**
 * Carga variables desde un archivo .env sin dependencias externas.
 * Las variables ya definidas en process.env tienen prioridad.
 */
export function loadEnv(path = ".env") {
  if (!existsSync(path)) return false;

  const content = readFileSync(path, "utf8");
  for (const rawLine of content.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#")) continue;

    const separator = line.indexOf("=");
    if (separator <= 0) continue;

    const key = line.slice(0, separator).trim();
    let value = line.slice(separator + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }

    if (key && !(key in process.env)) {
      process.env[key] = value;
    }
  }

  return true;
}
