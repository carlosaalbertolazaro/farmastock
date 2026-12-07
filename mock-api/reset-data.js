import { fileURLToPath } from "node:url";
import { JsonStore } from "./src/store.js";

const databasePath = process.env.DATA_FILE || fileURLToPath(new URL("./data/db.json", import.meta.url));
const store = new JsonStore(databasePath);
store.reset();
console.log("Datos de demostración restablecidos correctamente.");
