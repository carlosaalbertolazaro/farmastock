import { after, before, beforeEach, test } from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, rm } from "node:fs/promises";
import { join } from "node:path";
import { tmpdir } from "node:os";
import { createMockServer } from "../src/app.js";
import { JsonStore } from "../src/store.js";
import { verifyToken } from "../src/security.js";
import { sendPushToUsers } from "../src/push.js";

let temporaryDirectory;
let store;
let server;
let baseUrl;

before(async () => {
  temporaryDirectory = await mkdtemp(join(tmpdir(), "farmastock-mock-"));
  store = new JsonStore(join(temporaryDirectory, "db.json"));
  server = createMockServer(store);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  baseUrl = `http://127.0.0.1:${server.address().port}`;
});

beforeEach(() => store.reset());

after(async () => {
  await new Promise((resolve) => server.close(resolve));
  await rm(temporaryDirectory, { recursive: true, force: true });
});

async function request(path, { method = "GET", token, body } = {}) {
  const response = await fetch(`${baseUrl}${path}`, {
    method,
    headers: {
      ...(body ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  return { status: response.status, body: await response.json() };
}

async function login(email = "gerente@farmastock.local", password = "Admin123*") {
  const response = await request("/login", {
    method: "POST",
    body: { email, password },
  });
  assert.equal(response.status, 200);
  return response.body;
}

test("health y login entregan los roles admin y operador", async () => {
  const health = await request("/health");
  assert.equal(health.status, 200);
  assert.equal(health.body.status, "ok");

  const admin = await login();
  assert.equal(admin.user.role, "admin");
  assert.equal(admin.user.password, undefined);
  assert.ok(admin.accessToken);

  const operator = await login("operador@farmastock.local", "Operador123*");
  assert.equal(operator.user.role, "operador");

  const invalid = await request("/login", {
    method: "POST",
    body: { email: "gerente@farmastock.local", password: "incorrecta" },
  });
  assert.equal(invalid.status, 400);
});

test("lotes exige token y devuelve el inventario semilla ordenado", async () => {
  assert.equal((await request("/lotes")).status, 401);
  const { accessToken } = await login();
  const response = await request("/lotes", { token: accessToken });

  assert.equal(response.status, 200);
  assert.equal(response.body.length, 3);
  assert.equal(response.body[0].id, "batch-red");
  assert.equal(response.body[2].id, "batch-green");
});

test("recepcion y retiro de lotes son idempotentes", async () => {
  const { accessToken } = await login("operador@farmastock.local", "Operador123*");
  const batch = {
    id: "batch-test",
    productName: "Amoxicilina 250 mg",
    batchCode: "LOT-TEST",
    expirationDate: "2027-10-31",
    quantity: 25,
    branchName: "Sucursal Centro",
    photoUri: "content://test/photo.jpg",
    latitude: 16.6,
    longitude: -93.1,
    isWithdrawn: false,
  };

  assert.equal((await request("/lotes", { method: "POST", token: accessToken, body: batch })).status, 201);
  assert.equal((await request("/lotes", { method: "POST", token: accessToken, body: batch })).status, 200);
  const withdrawal = await request("/lotes/batch-test", {
    method: "PATCH",
    token: accessToken,
    body: { isWithdrawn: true },
  });
  assert.equal(withdrawal.status, 200);
  assert.equal(withdrawal.body.isWithdrawn, true);

  const list = await request("/lotes", { token: accessToken });
  assert.equal(list.body.length, 4);
});

test("foto de lote compartida llega a otro usuario como data image", async () => {
  const operator = await login("operador@farmastock.local", "Operador123*");
  const sharedPhoto = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/2w==";
  const id = "batch-shared-photo";
  const created = await request("/lotes", {
    method: "POST",
    token: operator.accessToken,
    body: {
      id,
      productName: "Ibuprofeno",
      batchCode: "LOT-SHARED-PHOTO",
      expirationDate: "2027-12-31",
      quantity: 5,
      branchName: "Sucursal Centro",
      photoUri: sharedPhoto,
      latitude: 16.6,
      longitude: -93.1,
    },
  });
  assert.equal(created.status, 201);

  const admin = await login();
  const listed = await request("/lotes", { token: admin.accessToken });
  const batch = listed.body.find((candidate) => candidate.id === id);
  assert.equal(batch.photoUri, sharedPhoto);
  assert.equal(batch.photoUri.startsWith("data:image/"), true);
});

test("edición de lote valida campos y conserva evidencia", async () => {
  const { accessToken } = await login("operador@farmastock.local", "Operador123*");
  const batch = {
    id: "batch-edit",
    productName: "Amoxicilina 250 mg",
    batchCode: "LOT-EDIT",
    expirationDate: "2027-10-31",
    quantity: 25,
    branchName: "Sucursal Centro",
    photoUri: "content://test/photo.jpg",
    latitude: 16.6,
    longitude: -93.1,
    isWithdrawn: true,
  };
  assert.equal((await request("/lotes", { method: "POST", token: accessToken, body: batch })).status, 201);

  const edited = await request("/lotes/batch-edit", {
    method: "PATCH",
    token: accessToken,
    body: {
      productName: "Amoxicilina 500 mg",
      batchCode: "LOT-EDIT-2",
      expirationDate: "2028-01-31",
      quantity: 30,
    },
  });
  assert.equal(edited.status, 200);
  assert.equal(edited.body.productName, "Amoxicilina 500 mg");
  assert.equal(edited.body.batchCode, "LOT-EDIT-2");
  assert.equal(edited.body.expirationDate, "2028-01-31");
  assert.equal(edited.body.quantity, 30);
  assert.equal(edited.body.photoUri, batch.photoUri);
  assert.equal(edited.body.latitude, batch.latitude);
  assert.equal(edited.body.longitude, batch.longitude);
  assert.equal(edited.body.branchName, batch.branchName);
  assert.equal(edited.body.isWithdrawn, true);

  assert.equal((await request("/lotes/batch-edit", {
    method: "PATCH", token: accessToken, body: { quantity: 0 },
  })).status, 400);
  assert.equal((await request("/lotes/batch-edit", {
    method: "PATCH", token: accessToken, body: { expirationDate: "2028-99-99" },
  })).status, 400);
  assert.equal((await request("/lotes/batch-edit", {
    method: "PATCH", token: accessToken, body: { productName: " " },
  })).status, 400);
});

test("solo admin aprueba mermas y operador conserva sus reportes", async () => {
  const operator = await login("operador@farmastock.local", "Operador123*");
  const ownReports = await request("/mermas", { token: operator.accessToken });
  assert.equal(ownReports.body.length, 2);

  const report = {
    id: "shrinkage-test",
    batchId: "batch-amber",
    batchLabel: "Insulina · LOT-RIESGO-002",
    reason: "Cadena de frío",
    notes: "Prueba",
    audioFilePath: "/cache/audio/test.m4a",
    photoUri: "content://test/damage.jpg",
    createdAt: Date.now(),
  };
  assert.equal((await request("/mermas", { method: "POST", token: operator.accessToken, body: report })).status, 201);
  assert.equal((await request("/mermas/shrinkage-test", {
    method: "PATCH",
    token: operator.accessToken,
    body: { reviewStatus: "APPROVED" },
  })).status, 403);

  const admin = await login();
  const review = await request("/mermas/shrinkage-test", {
    method: "PATCH",
    token: admin.accessToken,
    body: { reviewStatus: "APPROVED" },
  });
  assert.equal(review.status, 200);
  assert.equal(review.body.reviewStatus, "APPROVED");
  assert.equal(review.body.reviewedBy, "user-admin");
  assert.equal((await request("/mermas", { token: admin.accessToken })).body.length, 3);
});

test("las cuentas guardan hash y un JWT alterado se rechaza", async () => {
  const admin = await login();
  assert.equal(store.data.users[0].password, undefined);
  assert.ok(store.data.users[0].passwordHash);
  assert.ok(store.data.users[0].passwordSalt);

  const tampered = `${admin.accessToken.slice(0, -2)}xx`;
  assert.equal((await request("/lotes", { token: tampered })).status, 401);
  assert.equal((await request("/lotes", { token: "no-es-un-jwt" })).status, 401);
});

test("contacto y dispositivos quedan registrados", async () => {
  const { accessToken } = await login();
  const contact = await request("/contacto", {
    method: "POST",
    token: accessToken,
    body: { subject: "Revisión de lote", message: "Necesito validar una caducidad." },
  });
  assert.equal(contact.status, 201);
  assert.equal(contact.body.status, "RECEIVED");

  const contactAlias = await request("/contact", {
    method: "POST",
    token: accessToken,
    body: { subject: "Alias", message: "El endpoint contact también responde." },
  });
  assert.equal(contactAlias.status, 201);
  assert.equal(contactAlias.body.status, "RECEIVED");

  const device = await request("/devices", {
    method: "POST",
    token: accessToken,
    body: { token: "fcm-test-token", platform: "ANDROID", deviceName: "Emulador" },
  });
  assert.equal(device.status, 201);
  assert.equal(store.data.devices.length, 1);

  const unregister = await request("/devices/fcm-test-token", {
    method: "DELETE",
    token: accessToken,
  });
  assert.equal(unregister.status, 200);
  assert.equal(unregister.body.status, "UNREGISTERED");
  assert.equal(store.data.devices.length, 0);

  assert.equal((await request("/devices/fcm-test-token", {
    method: "DELETE",
    token: accessToken,
  })).status, 404);
});

test("registro crea operador y users/me devuelve el perfil autenticado", async () => {
  const registration = await request("/register", {
    method: "POST",
    body: { email: "nuevo@farmastock.local", password: "Nuevo123*", role: "admin" },
  });
  assert.equal(registration.status, 201);
  assert.equal(registration.body.user.role, "operador");

  const profile = await request("/users/me", { token: registration.body.accessToken });
  assert.equal(profile.status, 200);
  assert.equal(profile.body.email, "nuevo@farmastock.local");

  const duplicate = await request("/register", {
    method: "POST",
    body: { email: "nuevo@farmastock.local", password: "Nuevo123*" },
  });
  assert.equal(duplicate.status, 409);
});

test("gerente crea personal sin seed y roles no pueden autoescalarse", async () => {
  const admin = await login();
  const created = await request("/users", {
    method: "POST",
    token: admin.accessToken,
    body: {
      name: "María Trabajadora",
      email: "maria@farmastock.local",
      password: "Temporal123*",
      role: "operador",
    },
  });
  assert.equal(created.status, 201);
  assert.equal(created.body.role, "operador");
  assert.equal(created.body.password, undefined);
  assert.equal(created.body.mustChangePassword, true);

  const createdLogin = await login("maria@farmastock.local", "Temporal123*");
  assert.equal(createdLogin.user.role, "operador");
  assert.equal((await request("/users", {
    method: "POST",
    token: createdLogin.accessToken,
    body: { name: "Intruso", email: "x@farmastock.local", password: "Temporal123*", role: "admin" },
  })).status, 403);

  const listed = await request("/users", { token: admin.accessToken });
  assert.ok(listed.body.some((entry) => entry.email === "maria@farmastock.local"));
  assert.ok(listed.body.every((entry) => entry.password === undefined));
});

test("el JWT expira y el push se omite sin cuenta de servicio", async () => {
  const admin = await login();
  const claims = verifyToken(admin.accessToken, store.data.jwtSecret);
  assert.equal(claims.role, "admin");
  assert.equal(
    verifyToken(admin.accessToken, store.data.jwtSecret, Date.now() + 9 * 60 * 60 * 1000),
    null,
  );

  const previousPath = process.env.FIREBASE_SERVICE_ACCOUNT_PATH;
  const previousInline = process.env.FIREBASE_SERVICE_ACCOUNT;
  delete process.env.FIREBASE_SERVICE_ACCOUNT_PATH;
  delete process.env.FIREBASE_SERVICE_ACCOUNT;

  const result = await sendPushToUsers(store, ["user-admin"], {
    title: "Prueba",
    body: "Sin credenciales",
  });
  assert.equal(result.skipped, true);

  if (previousPath !== undefined) process.env.FIREBASE_SERVICE_ACCOUNT_PATH = previousPath;
  if (previousInline !== undefined) process.env.FIREBASE_SERVICE_ACCOUNT = previousInline;
});
