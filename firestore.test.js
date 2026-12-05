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
const CHARLIE_UID = "charlie_789";
const HOUSEHOLD_ID = "FAM_ALICE123";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

async function seedAliceHousehold() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Silva",
      householdId: HOUSEHOLD_ID,
      themeMode: "SYSTEM",
      baseCurrency: "BRL",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc(HOUSEHOLD_ID).set({
      householdId: HOUSEHOLD_ID,
      name: "Família Silva",
      ownerId: ALICE_UID,
      monthlyIncomeBrl: 12000.0,
      needsPercentage: 50,
      wantsPercentage: 30,
      savingsPercentage: 20,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("households").doc(HOUSEHOLD_ID).collection("tasks").get());
  await assertFails(unauthDb.collection("households").doc(HOUSEHOLD_ID).collection("transactions").get());
  await assertFails(
    unauthDb.collection("households").doc(HOUSEHOLD_ID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      householdId: HOUSEHOLD_ID,
      title: "Pagar luz",
      notes: "",
      category: "Finanças",
      priority: "HIGH",
      dateEpochDay: 20777,
      yearMonth: "2026-11",
      alarmHour: 9,
      alarmMinute: 0,
      alarmEnabled: true,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile and Household creation, updates, and family member sharing work as expected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates her user profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Silva",
      householdId: HOUSEHOLD_ID,
      themeMode: "DARK",
      baseCurrency: "BRL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can read her household doc even before it exists (returns empty snapshot without PERMISSION_DENIED)
  await assertSucceeds(aliceDb.collection("households").doc(HOUSEHOLD_ID).get());

  // Alice creates the household
  await assertSucceeds(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).set({
      householdId: HOUSEHOLD_ID,
      name: "Família Silva",
      ownerId: ALICE_UID,
      monthlyIncomeBrl: 15000.0,
      needsPercentage: 50,
      wantsPercentage: 30,
      savingsPercentage: 20,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid 50/30/20 sum (e.g. 60+30+20 = 110)
  await assertFails(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).update({
      needsPercentage: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob joins Alice's household by setting his householdId
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Roberto Silva",
      householdId: HOUSEHOLD_ID,
      themeMode: "LIGHT",
      baseCurrency: "BRL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can now read and update the shared household budget
  await assertSucceeds(bobDb.collection("households").doc(HOUSEHOLD_ID).get());
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).update({
      monthlyIncomeBrl: 16500.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Charlie (non-member) cannot read or update Alice's household
  await assertFails(charlieDb.collection("households").doc(HOUSEHOLD_ID).get());
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).update({
      monthlyIncomeBrl: 100.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tasks CRUD, completion checkbox update, and list on empty and populated household subcollection", async () => {
  await seedAliceHousehold();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const tasksRef = aliceDb.collection("households").doc(HOUSEHOLD_ID).collection("tasks");

  // Listing empty subcollection succeeds immediately for household member
  await assertSucceeds(tasksRef.get());

  await assertSucceeds(
    tasksRef.doc("task_1").set({
      userId: ALICE_UID,
      householdId: HOUSEHOLD_ID,
      title: "Revisar fatura do cartão",
      notes: "Verificar compras em USD",
      category: "Finanças",
      priority: "HIGH",
      dateEpochDay: 20777,
      yearMonth: "2026-11",
      alarmHour: 14,
      alarmMinute: 30,
      alarmEnabled: true,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Check task as completed (partial update)
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Listing populated subcollection succeeds
  await assertSucceeds(tasksRef.get());

  // Non-member query fails
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("tasks").get()
  );

  // Extra @DocumentId 'id' key is rejected
  await assertFails(
    tasksRef.doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      householdId: HOUSEHOLD_ID,
      title: "Invalid ID field",
      notes: "",
      category: "Casa",
      priority: "LOW",
      dateEpochDay: 20777,
      yearMonth: "2026-11",
      alarmHour: 10,
      alarmMinute: 0,
      alarmEnabled: false,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Transactions, Subscriptions, and SavingsGoals CRUD and subcollection list alignment", async () => {
  await seedAliceHousehold();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const houseRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);

  // Empty list queries succeed
  await assertSucceeds(houseRef.collection("transactions").get());
  await assertSucceeds(houseRef.collection("subscriptions").get());
  await assertSucceeds(houseRef.collection("savings_goals").get());
  await assertSucceeds(houseRef.collection("loans").get());

  // Create transaction with full payload including paymentMethod and digitableLine
  await assertSucceeds(
    houseRef.collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      householdId: HOUSEHOLD_ID,
      title: "Software Cloud USD",
      amountOriginal: 20.0,
      currency: "USD",
      exchangeRateToBrl: 5.8,
      amountBrl: 116.0,
      type: "EXPENSE",
      budgetBucket: "WANTS",
      category: "Tecnologia",
      dateEpochDay: 20777,
      yearMonth: "2026-11",
      recurringSourceId: "",
      createdByName: "Alice Silva",
      accountId: "acc_nubank",
      accountName: "Nubank",
      destinationAccountId: "",
      destinationAccountName: "",
      isRecurring: false,
      paymentMethod: "PIX",
      digitableLine: "23793381286008301352856000063307789840000011600",
      pixCode: "00020126580014BR.GOV.BCB.PIX0136123e4567-e12b-12d1-a456-4266554400005204000053039865802BR5913CONCESSIONARIA6009SAO PAULO62070503***6304ABCD",
      isCreditCard: false,
      installmentCount: 1,
      installmentIndex: 1,
      parentTransactionId: "",
      isPaid: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update transaction including paymentMethod, digitableLine, and pixCode
  await assertSucceeds(
    houseRef.collection("transactions").doc("tx_1").update({
      paymentMethod: "DEBIT",
      digitableLine: "34191790010104351004791020150008291070026000",
      pixCode: "00020126360014BR.GOV.BCB.PIX0114+5521999999999",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(houseRef.collection("transactions").get());

  // Create recurring subscription bill with digitableLine and pixCode
  await assertSucceeds(
    houseRef.collection("subscriptions").doc("sub_1").set({
      userId: ALICE_UID,
      householdId: HOUSEHOLD_ID,
      title: "Netflix Família",
      amountOriginal: 59.9,
      currency: "BRL",
      exchangeRateToBrl: 1.0,
      amountBrl: 59.9,
      category: "Streaming",
      budgetBucket: "WANTS",
      dueDayOfMonth: 15,
      reminderDaysBefore: 3,
      autoPostEnabled: true,
      lastPostedYearMonth: "2026-11",
      active: true,
      digitableLine: "23793381286008301352856000063307789840000005990",
      pixCode: "00020126580014BR.GOV.BCB.PIX0136netflix-pix-key",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    houseRef.collection("subscriptions").doc("sub_1").update({
      digitableLine: "23793381286008301352856000063307789840000006990",
      pixCode: "00020126580014BR.GOV.BCB.PIX0136netflix-updated-pix",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(houseRef.collection("subscriptions").get());

  // Create custom family savings goal with linked Caixinha fields
  await assertSucceeds(
    houseRef.collection("savings_goals").doc("goal_1").set({
      userId: ALICE_UID,
      householdId: HOUSEHOLD_ID,
      title: "Reserva Familiar de Emergência",
      targetAmountBrl: 30000.0,
      currentAmountBrl: 8500.0,
      incomePercentage: 15,
      category: "Reserva",
      targetYearMonth: "2027-06",
      purposeOrInstitution: "Caixinha Nubank RDB 100% CDI",
      linkedAccountId: "acc_nubank",
      linkedAccountName: "Nubank",
      monthlyTargetContributionBrl: 1200.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    houseRef.collection("savings_goals").doc("goal_1").update({
      currentAmountBrl: 9500.0,
      purposeOrInstitution: "Tesouro Selic / Nubank",
      linkedAccountId: "acc_nubank",
      linkedAccountName: "Nubank",
      monthlyTargetContributionBrl: 1500.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(houseRef.collection("savings_goals").get());

  // Create and update an installment-based loan in households/{householdId}/loans/{loanId}
  await assertSucceeds(
    houseRef.collection("loans").doc("loan_1").set({
      id: "loan_1",
      householdId: HOUSEHOLD_ID,
      title: "Financiamento Carro",
      counterpartyName: "Itaú",
      type: "A_PAGAR",
      principalAmountBrl: 24000.0,
      requestedAmountBrl: 24000.0,
      requestedAmount: 24000.0,
      totalFinalAmountBrl: 30000.0,
      totalAmount: 30000.0,
      installmentCount: 24,
      totalInstallments: 24,
      installmentAmountBrl: 1250.0,
      installmentAmount: 1250.0,
      paidInstallments: 2,
      paidAmountBrl: 2500.0,
      dueDayOfMonth: 10,
      privacyScope: "FAMILY",
      createdByUserId: ALICE_UID,
      createdByName: "Alice Silva",
      updatedAt: now,
    })
  );

  // Create a free-amount (Avulso) loan without fixed installments
  await assertSucceeds(
    houseRef.collection("loans").doc("loan_avulso").set({
      id: "loan_avulso",
      householdId: HOUSEHOLD_ID,
      title: "Empréstimo Irmão",
      counterpartyName: "Lucas",
      type: "A_RECEBER",
      principalAmountBrl: 0.0,
      requestedAmountBrl: 0.0,
      requestedAmount: 0.0,
      totalFinalAmountBrl: 1500.0,
      totalAmount: 1500.0,
      installmentCount: 0,
      totalInstallments: 0,
      installmentAmountBrl: 0.0,
      installmentAmount: 0.0,
      paidInstallments: 0,
      paidAmountBrl: 300.0,
      dueDayOfMonth: 15,
      privacyScope: "FAMILY",
      createdByUserId: ALICE_UID,
      createdByName: "Alice Silva",
      updatedAt: now,
    })
  );

  // Reject negative installmentAmount
  await assertFails(
    houseRef.collection("loans").doc("loan_bad").set({
      id: "loan_bad",
      householdId: HOUSEHOLD_ID,
      title: "Inválido",
      type: "A_PAGAR",
      installmentCount: 12,
      installmentAmount: -100.0,
      totalAmount: 1200.0,
      dueDayOfMonth: 10,
      updatedAt: now,
    })
  );

  await assertSucceeds(houseRef.collection("loans").get());

  // Cross-user isolation on subcollections
  const charlieHouseRef = charlieDb.collection("households").doc(HOUSEHOLD_ID);
  await assertFails(charlieHouseRef.collection("transactions").get());
  await assertFails(charlieHouseRef.collection("subscriptions").get());
  await assertFails(charlieHouseRef.collection("savings_goals").get());
  await assertFails(charlieHouseRef.collection("loans").get());
  await assertFails(charlieHouseRef.collection("price_history").get());
});

test("PriceSearchCity, MuralItem quotes, and price_history subcollection CRUD + isolation", async () => {
  await seedAliceHousehold();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const houseRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);

  // Update priceSearchCity + memberUids + muralItems with quote/paid fields
  await assertSucceeds(
    houseRef.update({
      memberUids: [ALICE_UID, BOB_UID],
      priceSearchCity: "Rio de Janeiro - RJ, Barra",
      muralItems: [
        {
          id: "mural_1",
          title: "Leite Integral",
          category: "Padaria / Laticínios",
          quantity: "2x",
          quotedPriceBrl: 5.49,
          quotedStoreName: "Zona Sul",
          quotedUrl: "https://www.zonasul.com.br/leite",
          completed: false,
          isNote: false,
        },
      ],
      updatedAt: now,
    })
  );

  // Household member creates price_history entry (without extra 'id' field)
  await assertSucceeds(
    houseRef.collection("price_history").doc("ph_1").set({
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      normalizedProduct: "leite integral",
      productName: "Leite Integral",
      unitPriceBrl: 5.29,
      storeName: "Guanabara",
      dateEpochDay: 20780,
      dateBr: "24/11/2026",
      createdAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Co-member Bob can read and list household price_history
  await assertSucceeds(bobDb.collection("households").doc(HOUSEHOLD_ID).collection("price_history").get());

  // Member can update price_history entry keeping userId/householdId intact
  await assertSucceeds(
    houseRef.collection("price_history").doc("ph_1").update({
      unitPriceBrl: 4.99,
      storeName: "Mundial",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra 'id' field or non-positive unitPriceBrl
  await assertFails(
    houseRef.collection("price_history").doc("ph_bad_id").set({
      id: "ph_bad_id",
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      productName: "Arroz 5kg",
      unitPriceBrl: 24.9,
      storeName: "Guanabara",
      dateEpochDay: 20780,
    })
  );
  await assertFails(
    houseRef.collection("price_history").doc("ph_bad_price").set({
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      productName: "Arroz 5kg",
      unitPriceBrl: -5.0,
      storeName: "Guanabara",
      dateEpochDay: 20780,
    })
  );

  // Non-member Charlie & unauthenticated cannot read or write price_history
  await assertFails(
    charlieDb.collection("households").doc(HOUSEHOLD_ID).collection("price_history").doc("ph_charlie").set({
      householdId: HOUSEHOLD_ID,
      userId: CHARLIE_UID,
      productName: "Café",
      unitPriceBrl: 18.0,
    })
  );
  await assertFails(unauthDb.collection("households").doc(HOUSEHOLD_ID).collection("price_history").get());

  // Member can delete price_history entry
  await assertSucceeds(houseRef.collection("price_history").doc("ph_1").delete());
});

test("Investments, investment_dividends, baby_vaccines, and brokerage targets CRUD + isolation", async () => {
  await seedAliceHousehold();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const houseRef = aliceDb.collection("households").doc(HOUSEHOLD_ID);

  // Update brokerageCashByScope & investmentClassTargets on household
  await assertSucceeds(
    houseRef.update({
      memberUids: [ALICE_UID, BOB_UID],
      brokerageCashByScope: { FAMILY: 1500.0, [`PERSONAL_${ALICE_UID}`]: 350.0 },
      investmentClassTargets: { "Ações": 35.0, "FIIs": 35.0, "Renda Fixa": 30.0 },
      updatedAt: now,
    })
  );

  // Create & update investment asset
  await assertSucceeds(
    houseRef.collection("investments").doc("inv_1").set({
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      ticker: "MXRF11",
      name: "Maxi Renda FII",
      assetClass: "FIIs",
      quantity: 100.0,
      averagePriceBrl: 10.12,
      totalFeesBrl: 0.0,
      currentPriceBrl: 10.45,
      realizedProfitBrl: 0.0,
      privacyScope: "FAMILY",
      createdAtMillis: Date.now(),
      updatedAt: now,
    })
  );

  // Co-member Bob can read & update asset keeping owner userId/householdId
  await assertSucceeds(bobDb.collection("households").doc(HOUSEHOLD_ID).collection("investments").get());
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("investments").doc("inv_1").update({
      currentPriceBrl: 10.50,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid assetClass or extra 'id' field
  await assertFails(
    houseRef.collection("investments").doc("inv_bad").set({
      id: "inv_bad",
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      ticker: "PETR4",
      name: "Petrobras",
      assetClass: "Ações",
      quantity: 10,
      averagePriceBrl: 38.0,
      currentPriceBrl: 40.0,
    })
  );
  await assertFails(
    houseRef.collection("investments").doc("inv_bad_class").set({
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      ticker: "PETR4",
      name: "Petrobras",
      assetClass: "INVALIDA",
      quantity: 10,
      averagePriceBrl: 38.0,
      currentPriceBrl: 40.0,
    })
  );

  // Create & confirm announced dividend
  await assertSucceeds(
    houseRef.collection("investment_dividends").doc("div_1").set({
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      ticker: "MXRF11",
      assetName: "Maxi Renda FII",
      assetClass: "FIIs",
      dividendType: "Rendimento FII",
      status: "ANNOUNCED",
      amountPerUnitBrl: 0.10,
      totalAmountBrl: 10.0,
      destinationMode: "BROKERAGE",
      privacyScope: "FAMILY",
      createdAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(
    houseRef.collection("investment_dividends").doc("div_1").update({
      status: "RECEIVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create & update baby vaccine
  await assertSucceeds(
    houseRef.collection("baby_vaccines").doc("vac_1").set({
      householdId: HOUSEHOLD_ID,
      userId: ALICE_UID,
      name: "BCG",
      protectionInfo: "Formas graves de tuberculose",
      doseLabel: "Dose única",
      recommendedAgeLabel: "Ao nascer",
      recommendedAgeMonths: 0,
      expectedEpochDay: 20800,
      expectedDateBr: "14/12/2026",
      status: "PENDING",
      actionDateEpochDay: 0,
      createdAtMillis: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("baby_vaccines").doc("vac_1").update({
      status: "TAKEN",
      actionDateEpochDay: 20801,
      actionDateBr: "15/12/2026",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user & unauthenticated denial
  const charlieHouse = charlieDb.collection("households").doc(HOUSEHOLD_ID);
  await assertFails(charlieHouse.collection("investments").get());
  await assertFails(charlieHouse.collection("investment_dividends").get());
  await assertFails(charlieHouse.collection("baby_vaccines").get());
  await assertFails(unauthDb.collection("households").doc(HOUSEHOLD_ID).collection("investments").get());
  await assertFails(unauthDb.collection("households").doc(HOUSEHOLD_ID).collection("baby_vaccines").get());

  // Clean up deletes
  await assertSucceeds(houseRef.collection("investments").doc("inv_1").delete());
  await assertSucceeds(houseRef.collection("investment_dividends").doc("div_1").delete());
  await assertSucceeds(houseRef.collection("baby_vaccines").doc("vac_1").delete());
});


