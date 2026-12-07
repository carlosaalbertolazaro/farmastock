import { createSign } from "node:crypto";
import { readFileSync } from "node:fs";

let cachedAccessToken = null;
let cachedAccessTokenExpiresAt = 0;

function normalizeServiceAccount(serviceAccount) {
  if (typeof serviceAccount.private_key === "string") {
    serviceAccount.private_key = serviceAccount.private_key.replace(/\\n/g, "\n");
  }
  return serviceAccount;
}

function readServiceAccount() {
  const inline = process.env.FIREBASE_SERVICE_ACCOUNT;
  const path = process.env.FIREBASE_SERVICE_ACCOUNT_PATH;
  if (inline) {
    try {
      return normalizeServiceAccount(JSON.parse(inline));
    } catch {
      console.warn("[push] FIREBASE_SERVICE_ACCOUNT no contiene JSON válido.");
      return null;
    }
  }
  if (path) {
    try {
      return normalizeServiceAccount(JSON.parse(readFileSync(path, "utf8")));
    } catch {
      console.warn("[push] no se pudo leer FIREBASE_SERVICE_ACCOUNT_PATH.");
      return null;
    }
  }
  return null;
}

function base64Url(value) {
  return Buffer.from(value).toString("base64url");
}

async function getAccessToken(serviceAccount) {
  if (cachedAccessToken && cachedAccessTokenExpiresAt > Date.now() + 60_000) {
    return cachedAccessToken;
  }
  const now = Math.floor(Date.now() / 1000);
  const header = base64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64Url(
    JSON.stringify({
      iss: serviceAccount.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: "https://oauth2.googleapis.com/token",
      iat: now,
      exp: now + 3600,
    }),
  );
  const signer = createSign("RSA-SHA256");
  signer.update(`${header}.${claims}`);
  signer.end();
  const assertion = `${header}.${claims}.${signer.sign(serviceAccount.private_key).toString("base64url")}`;

  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!response.ok) {
    const detail = await response.text();
    throw new Error(`No se pudo obtener token de Firebase: ${response.status} ${detail}`);
  }
  const json = await response.json();
  cachedAccessToken = json.access_token;
  cachedAccessTokenExpiresAt = Date.now() + Number(json.expires_in || 3600) * 1000;
  return cachedAccessToken;
}

async function sendOne(serviceAccount, token, payload) {
  const accessToken = await getAccessToken(serviceAccount);
  const projectId = serviceAccount.project_id || process.env.FIREBASE_PROJECT_ID;
  if (!projectId) throw new Error("Falta project_id en la cuenta de servicio.");

  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          // Data-only: FarmaStockMessagingService crea la notificación,
          // registra el historial y aplica canal + deep link. FCM no duplica.
          data: {
            title: String(payload.title || "Alerta FarmaStock"),
            body: String(payload.body || "Revisa la prioridad de salida de tus lotes."),
            ...Object.fromEntries(
              Object.entries(payload.data || {}).map(([key, value]) => [key, String(value)]),
            ),
          },
          android: {
            priority: "high",
            notification: { channel_id: "fefo_alerts" },
          },
        },
      }),
    },
  );

  if (response.ok) return { token, ok: true };

  const detail = await response.text();
  const unregistered = response.status === 404 || detail.includes("UNREGISTERED");
  return { token, ok: false, unregistered, detail };
}

/**
 * Envía una notificación a todos los dispositivos de los usuarios indicados.
 * Si Firebase no está configurado, devuelve skipped y no interrumpe el proceso
 * de negocio. La cuenta de servicio se lee solo del entorno del servidor.
 */
export async function sendPushToUsers(store, userIds, payload) {
  const serviceAccount = readServiceAccount();
  if (!serviceAccount) {
    return { skipped: true, reason: "FIREBASE_SERVICE_ACCOUNT no configurado." };
  }
  const wanted = new Set(userIds);
  const tokens = [
    ...new Set(
      store.data.devices
        .filter((device) => wanted.has(device.userId) && device.token)
        .map((device) => device.token),
    ),
  ];
  if (tokens.length === 0) return { skipped: true, reason: "Sin dispositivos registrados." };

  const results = [];
  for (const token of tokens) {
    try {
      const result = await sendOne(serviceAccount, token, payload);
      results.push(result);
      if (result.unregistered) {
        store.data.devices = store.data.devices.filter((device) => device.token !== token);
        store.save();
      }
    } catch (error) {
      results.push({ token, ok: false, detail: error.message });
    }
  }
  return { skipped: false, results };
}
