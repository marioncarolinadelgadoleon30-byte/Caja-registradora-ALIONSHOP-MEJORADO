const { describe, it, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "alionshopsotre";
const DB_ID = "ai-studio-android-alionsho-b9dc5e61-a086-4d32-8969-4b56ff63dbe1";
const STORE_ID = "alionshop_principal";

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function ownerCtx() {
  return testEnv.authenticatedContext("owner_1", { email: "owner@alionshop.app" });
}

function strangerCtx() {
  return testEnv.authenticatedContext("stranger_2", { email: "other@example.com" });
}

function unauthCtx() {
  return testEnv.unauthenticatedContext();
}

function pastTs() {
  return new Date(Date.now() - 5000);
}

function futureTs() {
  return new Date(Date.now() + 600000);
}

function baseStore(ownerId = "owner_1") {
  const ts = pastTs();
  return {
    ownerId,
    memberUids: [ownerId],
    storeName: "AlionShop STORE",
    rif: "J-00000000-0",
    address: "Maracaibo, Edo. Zulia",
    phone: "+58 414 000 0000",
    thankYouMessage: "Gracias por tu compra",
    bcvRate: 52.0,
    binanceRate: 56.5,
    bcvSource: "DolarApi BCV",
    binanceSource: "Binance P2P",
    defaultRateType: "BCV",
    nextInvoiceSeq: 5,
    customCategories: ["Bolsos y bandoleros", "Vasos y termos"],
    deliveryZonesJson: JSON.stringify([{ name: "Centro", costUsd: 3.0 }]),
    createdAt: ts,
    updatedAt: ts
  };
}

function baseProduct(ownerId = "owner_1") {
  const ts = pastTs();
  return {
    ownerId,
    memberUids: [ownerId],
    localId: 1,
    name: "Termo Térmico 30oz",
    sku: "TRM-30",
    barcode: "7591000000011",
    category: "Vasos y termos",
    costUsd: 9.5,
    priceUsd: 22.0,
    divisaPriceUsd: 19.0,
    minStock: 2,
    notes: "Doble pared",
    drawableResName: "img_prod_termo_1798410328279",
    imageBase64: "",
    singleStock: true,
    singleStockQty: 12,
    variantsJson: "[]",
    wholesaleMinQty: 3,
    wholesalePriceUsd: 18.0,
    wholesaleDiscountPct: 0.0,
    createdAt: ts,
    updatedAt: ts
  };
}

function baseQuote(ownerId = "owner_1") {
  const ts = pastTs();
  return {
    ownerId,
    memberUids: [ownerId],
    quoteNumber: "COT-0001",
    timestamp: Date.now(),
    customerName: "María Pérez",
    customerCedula: "V-20123456",
    customerPhone: "+58 414 111 2233",
    rateType: "BCV",
    rateValue: 52.0,
    subtotalUsd: 22.0,
    discountUsd: 0.0,
    totalUsd: 25.0,
    totalBs: 1300.0,
    itemsJson: JSON.stringify([{ productName: "Termo Térmico 30oz", quantity: 1, unitPriceUsd: 22.0 }]),
    status: "PENDING",
    notes: "Presupuesto válido 24h",
    delivery: true,
    deliveryAddress: "Av. Bella Vista, Maracaibo",
    deliveryCostUsd: 3.0,
    deliveryNote: "Portón gris",
    validityText: "Válida por 24 horas",
    wholesaleSavingsUsd: 0.0,
    bcvTotalBs: 1300.0,
    binanceTotalBs: 1412.5,
    createdAt: ts,
    updatedAt: ts
  };
}

describe("AlionShop Firestore Security Rules", () => {
  it("denies unauthenticated read/write", async () => {
    const db = unauthCtx().firestore();
    await assertFails(db.doc(`stores/${STORE_ID}`).set(baseStore()));
    await assertFails(db.doc(`stores/${STORE_ID}`).get());
    await assertFails(
      db.collection(`stores/${STORE_ID}/products`).where("ownerId", "==", "owner_1").get()
    );
  });

  it("allows owner to create, read, update store config and denies stranger", async () => {
    const ownerDb = ownerCtx().firestore();
    const strangerDb = strangerCtx().firestore();

    await assertSucceeds(ownerDb.doc(`stores/${STORE_ID}`).set(baseStore()));
    await assertSucceeds(ownerDb.doc(`stores/${STORE_ID}`).get());
    await assertSucceeds(
      ownerDb.doc(`stores/${STORE_ID}`).update({
        bcvRate: 54.25,
        updatedAt: pastTs()
      })
    );

    await assertFails(strangerDb.doc(`stores/${STORE_ID}`).get());
    await assertFails(
      strangerDb.doc(`stores/${STORE_ID}`).update({
        bcvRate: 99.0,
        updatedAt: pastTs()
      })
    );
  });

  it("validates products create/list/update/delete and blocks extra keys & future timestamps", async () => {
    const ownerDb = ownerCtx().firestore();
    const strangerDb = strangerCtx().firestore();
    const pRef = ownerDb.doc(`stores/${STORE_ID}/products/prod_1`);

    await assertSucceeds(pRef.set(baseProduct()));
    await assertSucceeds(
      ownerDb.collection(`stores/${STORE_ID}/products`).where("memberUids", "array-contains", "owner_1").get()
    );
    await assertSucceeds(pRef.update({ priceUsd: 24.0, updatedAt: pastTs() }));

    await assertFails(strangerDb.doc(`stores/${STORE_ID}/products/prod_1`).get());
    await assertFails(strangerDb.doc(`stores/${STORE_ID}/products/prod_1`).delete());

    // Extra undeclared field
    await assertFails(
      ownerDb.doc(`stores/${STORE_ID}/products/prod_bad`).set({
        ...baseProduct(),
        rogueField: true
      })
    );

    // Future timestamp
    await assertFails(
      ownerDb.doc(`stores/${STORE_ID}/products/prod_future`).set({
        ...baseProduct(),
        createdAt: futureTs()
      })
    );

    // Immutable ownerId change
    await assertFails(pRef.update({ ownerId: "stranger_2", updatedAt: pastTs() }));

    await assertSucceeds(pRef.delete());
  });

  it("supports quotes lifecycle (create, convert, delete) and denies unauthorized access", async () => {
    const ownerDb = ownerCtx().firestore();
    const strangerDb = strangerCtx().firestore();
    const qRef = ownerDb.doc(`stores/${STORE_ID}/quotes/q_1`);

    await assertSucceeds(qRef.set(baseQuote()));
    await assertSucceeds(
      ownerDb.collection(`stores/${STORE_ID}/quotes`).where("memberUids", "array-contains", "owner_1").get()
    );
    await assertSucceeds(qRef.update({ status: "CONVERTED", updatedAt: pastTs() }));
    await assertFails(qRef.update({ status: "INVALID_STATUS", updatedAt: pastTs() }));
    await assertFails(strangerDb.doc(`stores/${STORE_ID}/quotes/q_1`).get());
    await assertSucceeds(qRef.delete());
  });

  it("supports invoices, fiados, and expenses writes matching Kotlin schema", async () => {
    const ownerDb = ownerCtx().firestore();
    const ts = pastTs();

    await assertSucceeds(
      ownerDb.doc(`stores/${STORE_ID}/invoices/inv_1`).set({
        ownerId: "owner_1",
        memberUids: ["owner_1"],
        invoiceNumber: "#0001",
        timestamp: Date.now(),
        customerName: "Carlos Ramírez",
        customerCedula: "V-18452901",
        customerPhone: "+58 412 555 0194",
        rateType: "BCV",
        rateValue: 52.0,
        subtotalUsd: 22.0,
        discountUsd: 0.0,
        totalUsd: 22.0,
        totalBs: 1144.0,
        paymentsJson: "[]",
        itemsJson: "[]",
        fiadoBalanceUsd: 0.0,
        changeUsd: 0.0,
        changeBs: 0.0,
        wholesale: true,
        wholesaleSavingsUsd: 12.0,
        notes: "Pago exacto",
        createdAt: ts,
        updatedAt: ts
      })
    );

    await assertSucceeds(
      ownerDb.doc(`stores/${STORE_ID}/fiados/fiado_1`).set({
        ownerId: "owner_1",
        memberUids: ["owner_1"],
        customerName: "María González",
        customerCedula: "V-21309442",
        customerPhone: "+58 414 555 0248",
        invoiceNumber: "#0002",
        initialDebtUsd: 35.0,
        balanceUsd: 35.0,
        lastPaymentAt: null,
        paymentsJson: "[]",
        createdAtMillis: Date.now(),
        createdAt: ts,
        updatedAt: ts
      })
    );

    await assertSucceeds(
      ownerDb.doc(`stores/${STORE_ID}/expenses/exp_1`).set({
        ownerId: "owner_1",
        memberUids: ["owner_1"],
        timestamp: Date.now(),
        description: "Bolsas boutique",
        amountUsd: 4.5,
        amountBs: 234.0,
        usdCurrency: true,
        category: "Otros",
        paymentMethod: "Efectivo USD",
        createdAt: ts,
        updatedAt: ts
      })
    );
  });

  it("supports customers CRUD, blocks unauthorized access, and validates wholesale boolean", async () => {
    const ownerDb = ownerCtx().firestore();
    const strangerDb = strangerCtx().firestore();
    const cRef = ownerDb.doc(`stores/${STORE_ID}/customers/cust_v_20123456`);
    const ts = pastTs();

    await assertSucceeds(
      cRef.set({
        ownerId: "owner_1",
        memberUids: ["owner_1"],
        name: "Ana Torres",
        cedula: "V-20123456",
        phone: "+58 414 000 1122",
        wholesale: true,
        notes: "Cliente frecuente mayorista",
        updatedAtMillis: Date.now(),
        createdAt: ts,
        updatedAt: ts
      })
    );
    await assertSucceeds(
      ownerDb.collection(`stores/${STORE_ID}/customers`).where("memberUids", "array-contains", "owner_1").get()
    );
    await assertSucceeds(cRef.update({ wholesale: false, updatedAtMillis: Date.now(), updatedAt: pastTs() }));
    await assertFails(cRef.update({ wholesale: "yes", updatedAt: pastTs() }));
    await assertFails(strangerDb.doc(`stores/${STORE_ID}/customers/cust_v_20123456`).get());
    await assertFails(strangerDb.doc(`stores/${STORE_ID}/customers/cust_v_20123456`).delete());
    await assertSucceeds(cRef.delete());
  });

  it("supports productos Spanish-schema mirror with single numeric stock, colors array, stock-only update, and colors-only update", async () => {
    const ownerDb = ownerCtx().firestore();
    const strangerDb = strangerCtx().firestore();
    const pRef = ownerDb.doc(`stores/${STORE_ID}/productos/p_rel_pareja`);
    const ts = pastTs();

    // Without legacy per-color stock ('colores'), only single numeric 'stock' and 'colors' list
    await assertSucceeds(
      pRef.set({
        ownerId: "owner_1",
        memberUids: ["owner_1"],
        nombre: "Set Relojes Pareja Dorado",
        categoria: "Relojes",
        precio_usd: 40.0,
        stock: 1.5,
        colors: ["Dorado", "Negro"],
        fotos: ["img_reloj_set"],
        activo: true,
        venta_individual: true,
        precio_dama_usd: 22.0,
        precio_caballero_usd: 22.0,
        sueltos_dama: 0,
        sueltos_caballero: 1,
        pieza_suelta: "Queda: 1 Caballero",
        createdAt: ts,
        updatedAt: ts
      })
    );
    await assertSucceeds(
      ownerDb.collection(`stores/${STORE_ID}/productos`).where("memberUids", "array-contains", "owner_1").get()
    );
    // Partial update of ONLY numeric 'stock' (e.g. selling 0.5 watch set)
    await assertSucceeds(pRef.update({ stock: 1.0 }));
    // Partial update of ONLY 'colors' array (adding and removing colors)
    await assertSucceeds(pRef.update({ colors: ["Dorado", "Negro", "Plateado"] }));
    await assertSucceeds(pRef.update({ colors: [] }));
    // Invalid types rejected
    await assertFails(pRef.update({ stock: -0.5 }));
    await assertFails(pRef.update({ colors: "Dorado" }));
    await assertFails(strangerDb.doc(`stores/${STORE_ID}/productos/p_rel_pareja`).get());
    await assertFails(strangerDb.doc(`stores/${STORE_ID}/productos/p_rel_pareja`).delete());
    await assertSucceeds(pRef.delete());
  });

  it("supports stock-only and colors-only partial updates on products collection", async () => {
    const ownerDb = ownerCtx().firestore();
    const pRef = ownerDb.doc(`stores/${STORE_ID}/products/p_rel_1`);

    await assertSucceeds(
      pRef.set({
        ...baseProduct(),
        stock: 2.5,
        colors: ["Negro", "Dorado"]
      })
    );
    await assertSucceeds(pRef.update({ stock: 2.0 }));
    await assertSucceeds(pRef.update({ colors: ["Negro", "Plateado"] }));
    await assertFails(pRef.update({ stock: -1 }));
    await assertFails(pRef.update({ colors: { negro: 2 } }));
  });
});

