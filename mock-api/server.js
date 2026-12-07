import { fileURLToPath } from "node:url";
import { createMockServer } from "./src/app.js";
import { loadEnv } from "./src/env.js";
import { JsonStore } from "./src/store.js";

loadEnv();

const databasePath = process.env.DATA_FILE || fileURLToPath(new URL("./data/db.json", import.meta.url));
const store = new JsonStore(databasePath);
const port = Number(process.env.PORT || 3000);
const host = process.env.HOST || "0.0.0.0";
const server = createMockServer(store);

server.listen(port, host, () => {
  console.log(`\nFarmaStock API lista en http://localhost:${port}`);
  console.log(`Desde el emulador Android: http://10.0.2.2:${port}/`);
  console.log(`Base de datos: ${databasePath}`);
  console.log("Gerente: gerente@farmastock.local / Admin123*");
  console.log("Operador: operador@farmastock.local / Operador123*\n");
  if (!process.env.FIREBASE_SERVICE_ACCOUNT && !process.env.FIREBASE_SERVICE_ACCOUNT_PATH) {
    console.log("FCM: sin cuenta de servicio; los eventos se registran pero no se envían push.\n");
  }
});
