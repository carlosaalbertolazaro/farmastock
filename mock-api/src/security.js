import { createHmac, randomBytes, scryptSync, timingSafeEqual } from "node:crypto";

const TOKEN_TTL_MS = 8 * 60 * 60 * 1000;

function base64Url(value) {
  return Buffer.from(value).toString("base64url");
}

function signHmac(value, secret) {
  return createHmac("sha256", secret).update(value).digest("base64url");
}

export function hashPassword(password) {
  const salt = randomBytes(16).toString("hex");
  const derived = scryptSync(password, salt, 64).toString("hex");
  return { passwordSalt: salt, passwordHash: derived };
}

export function verifyPassword(password, user) {
  if (typeof password !== "string" || !user) return false;
  if (typeof user.passwordHash === "string" && typeof user.passwordSalt === "string") {
    const expected = Buffer.from(user.passwordHash, "hex");
    const actual = scryptSync(password, user.passwordSalt, expected.length);
    return expected.length === actual.length && timingSafeEqual(expected, actual);
  }
  // Compatibilidad con bases locales creadas antes de introducir hashes.
  return typeof user.password === "string" && user.password === password;
}

export function removePasswordFields(user) {
  const { password: _password, passwordHash: _hash, passwordSalt: _salt, ...safeUser } = user;
  return safeUser;
}

export function issueToken(user, secret, now = Date.now()) {
  const header = base64Url(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = base64Url(
    JSON.stringify({
      sub: user.id,
      role: user.role,
      iat: Math.floor(now / 1000),
      exp: Math.floor((now + TOKEN_TTL_MS) / 1000),
    }),
  );
  const body = `${header}.${payload}`;
  return `${body}.${signHmac(body, secret)}`;
}

export function verifyToken(token, secret, now = Date.now()) {
  if (typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [header, payload, signature] = parts;
  const expected = signHmac(`${header}.${payload}`, secret);
  const expectedBuffer = Buffer.from(expected);
  const signatureBuffer = Buffer.from(signature);
  if (expectedBuffer.length !== signatureBuffer.length) return null;
  if (!timingSafeEqual(expectedBuffer, signatureBuffer)) return null;
  try {
    const claims = JSON.parse(Buffer.from(payload, "base64url").toString("utf8"));
    if (!claims.sub || typeof claims.exp !== "number") return null;
    if (claims.exp * 1000 <= now) return null;
    return claims;
  } catch {
    return null;
  }
}

export function createJwtSecret() {
  return randomBytes(32).toString("hex");
}
