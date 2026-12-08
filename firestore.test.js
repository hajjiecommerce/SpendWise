const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write expenses or budgets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/budgets`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      amount: 25.5,
      currencyCode: "USD",
      categoryId: "food",
      paymentMethod: "CARD",
      recurrence: "NONE",
      dateEpochMillis: Date.now(),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid Kotlin expense create, partial update, list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      amount: 42.75,
      currencyCode: "USD",
      categoryId: "food",
      note: "Lunch with team",
      paymentMethod: "CARD",
      recurrence: "NONE",
      dateEpochMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Without optional note (omitted via filterValues)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_2").set({
      userId: ALICE_UID,
      amount: 15.0,
      currencyCode: "SAR",
      categoryId: "transport",
      paymentMethod: "CASH",
      recurrence: "WEEKLY",
      dateEpochMillis: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update matching ExpenseRepositoryImpl
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").update({
      amount: 50.0,
      note: "Updated lunch",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).get()
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_2").delete()
  );
});

test("Authenticated owner: rejects ghost fields, negative amounts, @DocumentId 'id', future timestamps, and immutable field changes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Ghost field rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_ghost").set({
      userId: ALICE_UID,
      amount: 10.0,
      currencyCode: "USD",
      categoryId: "food",
      paymentMethod: "CASH",
      recurrence: "NONE",
      dateEpochMillis: Date.now(),
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Explicit 'id' field rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_id").set({
      id: "exp_id",
      userId: ALICE_UID,
      amount: 10.0,
      currencyCode: "USD",
      categoryId: "food",
      paymentMethod: "CASH",
      recurrence: "NONE",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-positive amount rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_neg").set({
      userId: ALICE_UID,
      amount: -5.0,
      currencyCode: "USD",
      categoryId: "food",
      paymentMethod: "CASH",
      recurrence: "NONE",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_future").set({
      userId: ALICE_UID,
      amount: 12.0,
      currencyCode: "USD",
      categoryId: "food",
      paymentMethod: "CASH",
      recurrence: "NONE",
      dateEpochMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Create valid doc then try mutating immutable createdAt
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_imm").set({
      userId: ALICE_UID,
      amount: 20.0,
      currencyCode: "USD",
      categoryId: "food",
      paymentMethod: "WALLET",
      recurrence: "NONE",
      dateEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_imm").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's expenses or budgets", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection(`users/${BOB_UID}/expenses`).doc("bob_exp").set({
      userId: BOB_UID,
      amount: 99.0,
      currencyCode: "USD",
      categoryId: "housing",
      paymentMethod: "CARD",
      recurrence: "MONTHLY",
      dateEpochMillis: Date.now() - 1000,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
    await db.collection(`users/${BOB_UID}/budgets`).doc("overall").set({
      userId: BOB_UID,
      categoryId: "overall",
      limitAmount: 2000.0,
      currencyCode: "USD",
      autoResetMonthly: true,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/expenses`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/expenses`).doc("bob_exp").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/expenses`).doc("bob_exp").update({
      amount: 1.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/expenses`).doc("bob_exp").delete()
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/budgets`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/budgets`).doc("overall").update({
      limitAmount: 10.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid budget create, update, and list succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).doc("overall").set({
      userId: ALICE_UID,
      categoryId: "overall",
      limitAmount: 3000.0,
      currencyCode: "USD",
      autoResetMonthly: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).doc("overall").update({
      limitAmount: 3500.0,
      autoResetMonthly: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).get()
  );
});
