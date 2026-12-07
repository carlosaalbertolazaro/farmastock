import { createJwtSecret, hashPassword } from "./security.js";

function dateWithOffset(now, days) {
  const date = new Date(now);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

export function createSeedData(now = new Date()) {
  const timestamp = now.getTime();
  return {
    jwtSecret: process.env.JWT_SECRET || createJwtSecret(),
    users: [
      {
        id: "user-admin",
        name: "Gerente de Compras",
        email: "gerente@farmastock.local",
        ...hashPassword("Admin123*"),
        role: "admin",
      },
      {
        id: "user-operator",
        name: "Operador de Almacén",
        email: "operador@farmastock.local",
        ...hashPassword("Operador123*"),
        role: "operador",
      },
    ],
    sessions: {},
    lotes: [
      {
        id: "batch-green",
        productName: "Paracetamol 500 mg",
        batchCode: "LOT-VIGENTE-001",
        expirationDate: dateWithOffset(now, 120),
        quantity: 40,
        branchName: "Sucursal Centro",
        photoUri: "content://demo/paracetamol.jpg",
        latitude: 16.61582,
        longitude: -93.09024,
        isWithdrawn: false,
      },
      {
        id: "batch-amber",
        productName: "Insulina NPH 100 UI/ml",
        batchCode: "LOT-RIESGO-002",
        expirationDate: dateWithOffset(now, 12),
        quantity: 18,
        branchName: "Sucursal Centro",
        photoUri: "content://demo/insulina.jpg",
        latitude: 16.61582,
        longitude: -93.09024,
        isWithdrawn: false,
      },
      {
        id: "batch-red",
        productName: "Suero oral 500 ml",
        batchCode: "LOT-CADUCADO-003",
        expirationDate: dateWithOffset(now, -3),
        quantity: 7,
        branchName: "Sucursal Centro",
        photoUri: "content://demo/suero.jpg",
        latitude: 16.61582,
        longitude: -93.09024,
        isWithdrawn: false,
      },
    ],
    mermas: [
      {
        id: "shrinkage-pending",
        batchId: "batch-red",
        batchLabel: "Suero oral 500 ml · LOT-CADUCADO-003",
        reason: "Empaque dañado",
        notes: "Envases con pérdida de sellado detectados durante inspección.",
        audioFilePath: "/cache/audio/demo-merma.m4a",
        photoUri: "content://demo/merma-suero.jpg",
        reviewStatus: "PENDING",
        createdAt: timestamp - 60_000,
        reportedBy: "user-operator",
      },
      {
        id: "shrinkage-approved",
        batchId: "batch-amber",
        batchLabel: "Insulina NPH · LOT-RIESGO-002",
        reason: "Cadena de frío",
        notes: "Excursión de temperatura documentada.",
        audioFilePath: "/cache/audio/demo-frio.m4a",
        photoUri: "content://demo/merma-insulina.jpg",
        reviewStatus: "APPROVED",
        createdAt: timestamp - 120_000,
        reportedBy: "user-operator",
      },
    ],
    contacto: [],
    devices: [],
  };
}
