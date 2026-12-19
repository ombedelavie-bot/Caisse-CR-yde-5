const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TREASURER_UID = "treasurer_lavie";
const TREASURER_EMAIL = "ombedelavie@gmail.com";
const MEMBER_UID = "trainer_didier";
const MEMBER_EMAIL = "didier@example.org";
const CAISSE_ID = "yaounde5";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function treasurerDb() {
  return testEnv
    .authenticatedContext(TREASURER_UID, {
      email: TREASURER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function unverifiedSpoofDb() {
  return testEnv
    .authenticatedContext("spoof_uid", {
      email: TREASURER_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function memberDb() {
  return testEnv
    .authenticatedContext(MEMBER_UID, {
      email: MEMBER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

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

test("Unauthenticated user cannot read or write any treasury or user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("caisse").doc(CAISSE_ID).get());
  await assertFails(
    unauthDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );
  await assertFails(
    unauthDb.collection("caisse_private").doc(CAISSE_ID).get()
  );
  await assertFails(
    unauthDb.collection("caisse").doc(CAISSE_ID).set({
      caisseId: CAISSE_ID,
      orgName: "Hack",
      monthlyFee: 1000,
      currency: "FCFA",
      treasurerName: "Nobody",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Verified treasurer can create, update, and delete payments and transactions", async () => {
  const db = treasurerDb();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    db.collection("caisse").doc(CAISSE_ID).set({
      caisseId: CAISSE_ID,
      orgName: "Croix-Rouge Camerounaise - Comité d'Arrondissement de Yaoundé 5",
      monthlyFee: 1000,
      currency: "FCFA",
      treasurerName: "Ombede Lavie",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Payment create (no "id" field matching @DocumentId in Kotlin)
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-11-m5")
      .set({
        caisseId: CAISSE_ID,
        year: 2026,
        month: 11,
        memberId: "m5",
        memberName: "Abdourahman Moussa",
        amount: 1000,
        paidDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Payment create with extra "id" field must fail
  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-11-m4")
      .set({
        id: "2026-11-m4",
        caisseId: CAISSE_ID,
        year: 2026,
        month: 11,
        memberId: "m4",
        memberName: "Bodiong Loic",
        amount: 1000,
        paidDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Transaction create with optional refKey
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_cotis_1")
      .set({
        caisseId: CAISSE_ID,
        type: "cotisation",
        label: "Cotisation Décembre 2026 - Abdourahman Moussa",
        amount: 1000,
        txDate: "2026-12-18",
        refKey: "2026-11-m5",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Transaction create without optional refKey (expense)
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_dep_1")
      .set({
        caisseId: CAISSE_ID,
        type: "depense",
        label: "Achat de marqueurs",
        amount: 3500,
        txDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Partial update on transaction succeeds; immutable createdAt mutation fails
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_dep_1")
      .update({
        label: "Achat de marqueurs et fiches",
        updatedAt: now,
      })
  );

  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_dep_1")
      .update({
        createdAt: now,
        updatedAt: now,
      })
  );

  // Future timestamp rejected
  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_future")
      .set({
        caisseId: CAISSE_ID,
        type: "entree",
        label: "Future",
        amount: 500,
        txDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Private PIN config accessible to Treasurer
  await assertSucceeds(
    db.collection("caisse_private").doc(CAISSE_ID).set({
      caisseId: CAISSE_ID,
      pinHash: "1509442",
      treasurerUid: TREASURER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(db.collection("caisse_private").doc(CAISSE_ID).get());

  // Delete succeeds for Treasurer
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-11-m5")
      .delete()
  );
});

test("Regular trainer can read filtered treasury data but cannot write or read private config", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("caisse").doc(CAISSE_ID).set({
      caisseId: CAISSE_ID,
      orgName: "Croix-Rouge Camerounaise - Yaoundé 5",
      monthlyFee: 1000,
      currency: "FCFA",
      treasurerName: "Ombede Lavie",
      createdAt: past,
      updatedAt: past,
    });
    await adminDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-11-m5")
      .set({
        caisseId: CAISSE_ID,
        year: 2026,
        month: 11,
        memberId: "m5",
        memberName: "Abdourahman Moussa",
        amount: 1000,
        paidDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      });
    await adminDb.collection("caisse_private").doc(CAISSE_ID).set({
      caisseId: CAISSE_ID,
      pinHash: "1509442",
      treasurerUid: TREASURER_UID,
      createdAt: past,
      updatedAt: past,
    });
  });

  const db = memberDb();
  // Read allowed with aligned filter
  await assertSucceeds(db.collection("caisse").doc(CAISSE_ID).get());
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );
  await assertSucceeds(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );

  // Unfiltered query must fail
  await assertFails(
    db.collection("caisse").doc(CAISSE_ID).collection("payments").get()
  );

  // Private PIN config forbidden
  await assertFails(db.collection("caisse_private").doc(CAISSE_ID).get());

  // Writes forbidden for regular trainer
  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-11-m1")
      .set({
        caisseId: CAISSE_ID,
        year: 2026,
        month: 11,
        memberId: "m1",
        memberName: "Ombede Lavie",
        amount: 1000,
        paidDate: "2026-12-18",
        recordedByUid: MEMBER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-11-m5")
      .delete()
  );
});

test("Email spoofing (email_verified=false) cannot obtain treasurer write access", async () => {
  const db = unverifiedSpoofDb();
  const past = new Date(Date.now() - 5000);
  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_spoof")
      .set({
        caisseId: CAISSE_ID,
        type: "depense",
        label: "Spoof attempt",
        amount: 99999,
        txDate: "2026-12-18",
        recordedByUid: "spoof_uid",
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(db.collection("caisse_private").doc(CAISSE_ID).get());
});

test("User profile isolation prevents cross-user reads and role self-escalation", async () => {
  const past = new Date(Date.now() - 5000);
  const mDb = memberDb();
  const tDb = treasurerDb();

  // Member can create own profile with role=member
  await assertSucceeds(
    mDb.collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Ebang Didier",
      role: "member",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Member cannot self-escalate to role=treasurer
  await assertFails(
    mDb.collection("users").doc(MEMBER_UID).update({
      role: "treasurer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Treasurer cannot read member's private profile doc
  await assertFails(tDb.collection("users").doc(MEMBER_UID).get());
});

test("Shadow update with ghost field and invalid types fail validation", async () => {
  const db = treasurerDb();
  const past = new Date(Date.now() - 5000);

  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("transactions")
      .doc("tx_ghost")
      .set({
        caisseId: CAISSE_ID,
        type: "depense",
        label: "Ghost field test",
        amount: 500,
        txDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        isVerified: true,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertFails(
    db
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("payments")
      .doc("2026-12-m5")
      .set({
        caisseId: CAISSE_ID,
        year: 2026,
        month: 12, // invalid month (>11)
        memberId: "m5",
        memberName: "Abdourahman Moussa",
        amount: 1000,
        paidDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Formation sessions and material expenses enforce treasurer-only writes and filtered reads", async () => {
  const tDb = treasurerDb();
  const mDb = memberDb();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  // Treasurer can create a training session with optional notes
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_1")
      .set({
        caisseId: CAISSE_ID,
        title: "Session PSC1 - Cohorte 1",
        sessionDate: "2026-12-18",
        traineeCount: 20,
        trainerCount: 4,
        notes: "Comité Yaoundé 5",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Partial update succeeds; invalid traineeCount=0 fails
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_1")
      .update({
        traineeCount: 25,
        updatedAt: now,
      })
  );

  await assertFails(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_bad")
      .set({
        caisseId: CAISSE_ID,
        title: "Invalid",
        sessionDate: "2026-12-18",
        traineeCount: 0,
        trainerCount: 4,
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Treasurer can create a material expense linked to session
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("material_expenses")
      .doc("mat_1")
      .set({
        caisseId: CAISSE_ID,
        sessionId: "ses_1",
        label: "Bandages et compresses",
        amount: 18000,
        expenseDate: "2026-12-18",
        recordedByUid: TREASURER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Regular member can read filtered lists
  await assertSucceeds(
    mDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );
  await assertSucceeds(
    mDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("material_expenses")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );

  // Unfiltered queries & unauth reads fail
  await assertFails(
    mDb.collection("caisse").doc(CAISSE_ID).collection("sessions").get()
  );
  await assertFails(
    unauthDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .where("caisseId", "==", CAISSE_ID)
      .get()
  );

  // Regular member cannot write or delete sessions or material expenses
  await assertFails(
    mDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("material_expenses")
      .doc("mat_hack")
      .set({
        caisseId: CAISSE_ID,
        sessionId: "ses_1",
        label: "Hack",
        amount: 500,
        expenseDate: "2026-12-18",
        recordedByUid: MEMBER_UID,
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    mDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_1")
      .delete()
  );

  // Treasurer can update beneficiary, invoiceRef, and paidIndemnityIds
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_1")
      .update({
        paidIndemnityIds: "m1,m2,m5",
        updatedAt: now,
      })
  );
  await assertFails(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_1")
      .update({
        paidIndemnityIds: "m1;DROP TABLE",
        updatedAt: now,
      })
  );
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("material_expenses")
      .doc("mat_1")
      .update({
        label: "Bandages stériles",
        amount: 20000,
        beneficiary: "Pharmacie Centrale",
        invoiceRef: "FAC-2026-014",
        updatedAt: now,
      })
  );

  // Treasurer can delete material expense and session
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("material_expenses")
      .doc("mat_1")
      .delete()
  );
  await assertSucceeds(
    tDb
      .collection("caisse")
      .doc(CAISSE_ID)
      .collection("sessions")
      .doc("ses_1")
      .delete()
  );
});
