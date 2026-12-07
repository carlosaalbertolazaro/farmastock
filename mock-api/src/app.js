import { createServer } from "node:http";
import { randomUUID } from "node:crypto";
import { hashPassword, issueToken, removePasswordFields, verifyPassword, verifyToken } from "./security.js";
import { sendPushToUsers } from "./push.js";

const publicUser = removePasswordFields;

function sendJson(response, status, payload) {
  const body = JSON.stringify(payload);
  response.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
  });
  response.end(body);
}

async function readJson(request) {
  let body = "";
  for await (const chunk of request) {
    body += chunk;
    if (Buffer.byteLength(body) > 12_000_000) {
      const error = new Error("El cuerpo de la solicitud es demasiado grande.");
      error.statusCode = 413;
      throw error;
    }
  }
  if (!body.trim()) return {};
  try {
    return JSON.parse(body);
  } catch {
    const error = new Error("JSON inválido.");
    error.statusCode = 400;
    throw error;
  }
}

function createSession(store, user) {
  return issueToken(user, store.data.jwtSecret);
}

function authenticatedUser(request, store) {
  const authorization = request.headers.authorization || "";
  const token = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  const claims = verifyToken(token, store.data.jwtSecret);
  if (!claims) return null;
  return store.data.users.find((user) => user.id === claims.sub) || null;
}

function pushErrorSummary(detail) {
  try {
    const parsed = JSON.parse(detail);
    return {
      code: parsed.error?.code,
      status: parsed.error?.status,
      message: parsed.error?.message,
      errorCode: parsed.error?.details?.find((entry) => entry.errorCode)?.errorCode,
    };
  } catch {
    return { message: String(detail || "").slice(0, 300) };
  }
}

function notify(store, userIds, payload) {
  void sendPushToUsers(store, userIds, payload).then((result) => {
    if (result.skipped) {
      console.warn("[push] omitido", {
        title: payload.title,
        reason: result.reason,
        recipients: userIds.length,
      });
      return;
    }
    for (const item of result.results || []) {
      if (item.ok) {
        console.log("[push] enviado", { title: payload.title });
      } else {
        console.warn("[push] no enviado", {
          title: payload.title,
          unregistered: item.unregistered,
          error: pushErrorSummary(item.detail),
        });
      }
    }
  }).catch(() => {
    // La notificación es un efecto secundario: no debe tumbar el proceso de negocio.
    console.warn("[push] error", { title: payload.title });
  });
}

function requireText(value, message) {
  if (typeof value !== "string" || !value.trim()) {
    const error = new Error(message);
    error.statusCode = 400;
    throw error;
  }
}

function validateBatch(body) {
  requireText(body.productName, "productName es obligatorio.");
  requireText(body.batchCode, "batchCode es obligatorio.");
  requireText(body.expirationDate, "expirationDate es obligatoria.");
  if (!/^\d{4}-\d{2}-\d{2}$/.test(body.expirationDate) || Number.isNaN(Date.parse(`${body.expirationDate}T00:00:00Z`))) {
    const error = new Error("expirationDate debe usar YYYY-MM-DD.");
    error.statusCode = 400;
    throw error;
  }
  if (!Number.isInteger(body.quantity) || body.quantity <= 0) {
    const error = new Error("quantity debe ser un entero positivo.");
    error.statusCode = 400;
    throw error;
  }
  requireText(body.photoUri, "photoUri es obligatoria para la evidencia.");
  if (typeof body.latitude !== "number" || typeof body.longitude !== "number") {
    const error = new Error("latitude y longitude son obligatorias.");
    error.statusCode = 400;
    throw error;
  }
}

function validateShrinkage(body) {
  requireText(body.batchId, "batchId es obligatorio.");
  requireText(body.batchLabel, "batchLabel es obligatorio.");
  requireText(body.reason, "reason es obligatorio.");
  requireText(body.audioFilePath, "audioFilePath es obligatorio.");
  requireText(body.photoUri, "photoUri es obligatorio.");
}

export function createMockServer(store) {
  return createServer(async (request, response) => {
    response.setHeader("Access-Control-Allow-Origin", "*");
    response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
    response.setHeader("Access-Control-Allow-Methods", "GET, POST, PATCH, DELETE, OPTIONS");

    try {
      if (request.method === "OPTIONS") return sendJson(response, 204, {});
      const url = new URL(request.url, "http://localhost");
      const path = url.pathname;
      const method = request.method;

      if (method === "GET" && path === "/health") {
        return sendJson(response, 200, {
          status: "ok",
          service: "FarmaStock Mock API",
          time: new Date().toISOString(),
        });
      }

      if (method === "POST" && path === "/login") {
        const body = await readJson(request);
        const email = String(body.email || "").trim().toLowerCase();
        const user = store.data.users.find((candidate) => candidate.email.toLowerCase() === email);
        if (!user || !verifyPassword(body.password, user)) {
          return sendJson(response, 400, { error: "Correo o contraseña incorrectos." });
        }
        const accessToken = createSession(store, user);
        return sendJson(response, 200, { accessToken, user: publicUser(user) });
      }

      if (method === "POST" && path === "/register") {
        const body = await readJson(request);
        const email = String(body.email || "").trim().toLowerCase();
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || String(body.password || "").length < 6) {
          return sendJson(response, 400, { error: "Correo o contraseña inválidos; usa al menos 6 caracteres." });
        }
        if (store.data.users.some((user) => user.email.toLowerCase() === email)) {
          return sendJson(response, 409, { error: "El correo ya está registrado." });
        }
        const user = {
          id: randomUUID(),
          name: email.split("@")[0],
          email,
          ...hashPassword(body.password),
          role: "operador",
        };
        store.data.users.push(user);
        const accessToken = createSession(store, user);
        store.save();
        return sendJson(response, 201, { accessToken, user: publicUser(user) });
      }

      const user = authenticatedUser(request, store);
      if (!user) return sendJson(response, 401, { error: "Token ausente, inválido o expirado." });

      if (method === "GET" && path === "/users/me") {
        return sendJson(response, 200, publicUser(user));
      }

      if (path === "/users" && user.role !== "admin") {
        return sendJson(response, 403, { error: "Solo el gerente puede administrar personal." });
      }

      if (method === "GET" && path === "/users" && user.role === "admin") {
        return sendJson(response, 200, store.data.users.map(publicUser));
      }

      if (method === "POST" && path === "/users") {
        if (user.role !== "admin") return sendJson(response, 403, { error: "Solo el gerente puede crear cuentas." });
        const body = await readJson(request);
        const email = String(body.email || "").trim().toLowerCase();
        const role = body.role || "operador";
        requireText(body.name, "name es obligatorio.");
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
          return sendJson(response, 400, { error: "Correo inválido." });
        }
        if (typeof body.password !== "string" || body.password.length < 6) {
          return sendJson(response, 400, { error: "La contraseña temporal debe tener al menos 6 caracteres." });
        }
        if (!["admin", "operador"].includes(role)) {
          return sendJson(response, 400, { error: "role debe ser admin u operador." });
        }
        if (store.data.users.some((candidate) => candidate.email.toLowerCase() === email)) {
          return sendJson(response, 409, { error: "El correo ya está registrado." });
        }
        const created = {
          id: randomUUID(),
          name: body.name.trim(),
          email,
          ...hashPassword(body.password),
          role,
          mustChangePassword: true,
        };
        store.data.users.push(created);
        store.save();
        return sendJson(response, 201, publicUser(created));
      }

      if (method === "GET" && path === "/lotes") {
        const batches = [...store.data.lotes].sort((a, b) =>
          a.expirationDate.localeCompare(b.expirationDate),
        );
        return sendJson(response, 200, batches);
      }

      if (method === "POST" && path === "/lotes") {
        const body = await readJson(request);
        validateBatch(body);
        const id = String(body.id || randomUUID());
        const index = store.data.lotes.findIndex((batch) => batch.id === id);
        const batch = {
          id,
          productName: body.productName.trim(),
          batchCode: body.batchCode.trim(),
          expirationDate: body.expirationDate,
          quantity: body.quantity,
          branchName: body.branchName || "Sucursal Centro",
          photoUri: body.photoUri,
          latitude: body.latitude,
          longitude: body.longitude,
          isWithdrawn: Boolean(body.isWithdrawn),
        };
        if (index >= 0) {
          store.data.lotes[index] = batch;
        } else {
          store.data.lotes.push(batch);
        }
        store.save();
        if (index < 0) {
          const expiresAt = Date.parse(`${batch.expirationDate}T00:00:00Z`);
          const daysRemaining = Math.ceil((expiresAt - Date.now()) / 86_400_000);
          if (Number.isFinite(daysRemaining) && daysRemaining <= 30) {
            const admins = store.data.users
              .filter((candidate) => candidate.role === "admin")
              .map((candidate) => candidate.id);
            notify(store, admins, {
              title: daysRemaining < 0 ? "Lote caducado recibido" : "Lote próximo a vencer",
              body: `${batch.productName} (${batch.batchCode}) vence en ${daysRemaining} días.`,
              data: { route: "dashboard" },
            });
          }
        }
        return sendJson(response, index >= 0 ? 200 : 201, batch);
      }

      const batchMatch = path.match(/^\/lotes\/([^/]+)$/);
      if (method === "PATCH" && batchMatch) {
        const id = decodeURIComponent(batchMatch[1]);
        const index = store.data.lotes.findIndex((candidate) => candidate.id === id);
        if (index < 0) return sendJson(response, 404, { error: "Lote no encontrado." });
        const body = await readJson(request);
        const updated = { ...store.data.lotes[index] };

        if (body.isWithdrawn !== undefined) {
          if (typeof body.isWithdrawn !== "boolean") {
            return sendJson(response, 400, { error: "isWithdrawn debe ser booleano." });
          }
          updated.isWithdrawn = body.isWithdrawn;
        }
        if (body.productName !== undefined) {
          requireText(body.productName, "productName es obligatorio.");
          updated.productName = body.productName.trim();
        }
        if (body.batchCode !== undefined) {
          requireText(body.batchCode, "batchCode es obligatorio.");
          updated.batchCode = body.batchCode.trim();
        }
        if (body.expirationDate !== undefined) {
          if (
            typeof body.expirationDate !== "string" ||
            !/^\d{4}-\d{2}-\d{2}$/.test(body.expirationDate) ||
            Number.isNaN(Date.parse(`${body.expirationDate}T00:00:00Z`))
          ) {
            return sendJson(response, 400, { error: "expirationDate debe usar YYYY-MM-DD." });
          }
          updated.expirationDate = body.expirationDate;
        }
        if (body.quantity !== undefined) {
          if (!Number.isInteger(body.quantity) || body.quantity <= 0) {
            return sendJson(response, 400, { error: "quantity debe ser un entero positivo." });
          }
          updated.quantity = body.quantity;
        }

        store.data.lotes[index] = updated;
        store.save();
        return sendJson(response, 200, updated);
      }

      if (method === "GET" && path === "/mermas") {
        const reports = user.role === "admin"
          ? store.data.mermas
          : store.data.mermas.filter((report) => report.reportedBy === user.id);
        return sendJson(response, 200, [...reports].sort((a, b) => b.createdAt - a.createdAt));
      }

      if (method === "POST" && path === "/mermas") {
        const body = await readJson(request);
        validateShrinkage(body);
        const id = String(body.id || randomUUID());
        const index = store.data.mermas.findIndex((report) => report.id === id);
        const existing = index >= 0 ? store.data.mermas[index] : null;
        const report = {
          id,
          batchId: body.batchId,
          batchLabel: body.batchLabel.trim(),
          reason: body.reason.trim(),
          notes: String(body.notes || ""),
          audioFilePath: body.audioFilePath,
          photoUri: body.photoUri,
          reviewStatus: existing?.reviewStatus || "PENDING",
          createdAt: Number(body.createdAt || Date.now()),
          reportedBy: existing?.reportedBy || user.id,
        };
        if (index >= 0) {
          store.data.mermas[index] = report;
        } else {
          store.data.mermas.push(report);
        }
        store.save();
        if (index < 0) {
          const admins = store.data.users
            .filter((candidate) => candidate.role === "admin")
            .map((candidate) => candidate.id);
          notify(store, admins, {
            title: "Nueva merma pendiente",
            body: `${report.batchLabel}: ${report.reason}`,
            data: { route: "shrinkage-review" },
          });
        }
        return sendJson(response, index >= 0 ? 200 : 201, report);
      }

      const shrinkageMatch = path.match(/^\/mermas\/([^/]+)$/);
      if (method === "PATCH" && shrinkageMatch) {
        if (user.role !== "admin") {
          return sendJson(response, 403, { error: "Solo el gerente puede revisar mermas." });
        }
        const id = decodeURIComponent(shrinkageMatch[1]);
        const report = store.data.mermas.find((candidate) => candidate.id === id);
        if (!report) return sendJson(response, 404, { error: "Merma no encontrada." });
        const body = await readJson(request);
        if (!["APPROVED", "REJECTED"].includes(body.reviewStatus)) {
          return sendJson(response, 400, { error: "reviewStatus debe ser APPROVED o REJECTED." });
        }
        report.reviewStatus = body.reviewStatus;
        report.reviewedBy = user.id;
        report.reviewedAt = Date.now();
        store.save();
        notify(store, [report.reportedBy], {
          title: body.reviewStatus === "APPROVED" ? "Merma aprobada" : "Merma rechazada",
          body: `${report.batchLabel}: ${report.reason}`,
          data: { route: "dashboard" },
        });
        return sendJson(response, 200, report);
      }

      if (method === "POST" && (path === "/contacto" || path === "/contact")) {
        const body = await readJson(request);
        requireText(body.subject, "subject es obligatorio.");
        requireText(body.message, "message es obligatorio.");
        const message = {
          id: randomUUID(),
          userId: user.id,
          subject: body.subject.trim(),
          message: body.message.trim(),
          status: "RECEIVED",
          createdAt: Date.now(),
        };
        store.data.contacto.push(message);
        store.save();
        return sendJson(response, 201, { id: message.id, status: message.status });
      }

      if (method === "POST" && path === "/devices") {
        const body = await readJson(request);
        requireText(body.token, "token es obligatorio.");
        const existing = store.data.devices.find((device) => device.token === body.token);
        const device = {
          id: existing?.id || randomUUID(),
          userId: user.id,
          token: body.token,
          platform: body.platform || "ANDROID",
          deviceName: body.deviceName || "Dispositivo Android",
          updatedAt: Date.now(),
        };
        if (existing) {
          Object.assign(existing, device);
        } else {
          store.data.devices.push(device);
        }
        store.save();
        return sendJson(response, existing ? 200 : 201, { id: device.id, status: "REGISTERED" });
      }

      const deviceMatch = path.match(/^\/devices\/([^/]+)$/);
      if (method === "DELETE" && deviceMatch) {
        const token = decodeURIComponent(deviceMatch[1]);
        const device = store.data.devices.find(
          (candidate) => candidate.token === token && candidate.userId === user.id,
        );
        if (!device) return sendJson(response, 404, { error: "Dispositivo no encontrado." });
        store.data.devices = store.data.devices.filter(
          (candidate) => candidate.token !== token,
        );
        store.save();
        return sendJson(response, 200, { status: "UNREGISTERED" });
      }

      return sendJson(response, 404, { error: "Ruta no encontrada." });
    } catch (error) {
      return sendJson(response, error.statusCode || 500, {
        error: error.statusCode ? error.message : "Error interno de la API local.",
      });
    }
  });
}
