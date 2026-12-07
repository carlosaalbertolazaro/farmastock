import { existsSync, mkdirSync, readFileSync, renameSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { createSeedData } from "./seed.js";
import { createJwtSecret, hashPassword } from "./security.js";

export class JsonStore {
  constructor(filePath) {
    this.filePath = filePath;
    this.data = this.load();
  }

  load() {
    if (existsSync(this.filePath)) {
      const data = JSON.parse(readFileSync(this.filePath, "utf8"));
      let changed = false;
      if (!data.jwtSecret || process.env.JWT_SECRET) {
        const expected = process.env.JWT_SECRET || createJwtSecret();
        if (data.jwtSecret !== expected) {
          data.jwtSecret = expected;
          changed = true;
        }
      }
      if (!Array.isArray(data.devices)) {
        data.devices = [];
        changed = true;
      }
      for (const user of data.users || []) {
        if (user.password && !user.passwordHash) {
          Object.assign(user, hashPassword(user.password));
          delete user.password;
          changed = true;
        }
      }
      this.data = data;
      if (changed) this.save();
      return data;
    }
    const seed = createSeedData();
    this.data = seed;
    this.save();
    return seed;
  }

  save() {
    mkdirSync(dirname(this.filePath), { recursive: true });
    const temporaryPath = `${this.filePath}.tmp`;
    writeFileSync(temporaryPath, `${JSON.stringify(this.data, null, 2)}\n`, "utf8");
    renameSync(temporaryPath, this.filePath);
  }

  reset() {
    this.data = createSeedData();
    this.save();
  }
}
