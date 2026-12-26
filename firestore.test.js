const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-messhisab-rules-test";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

function nowDate() {
  return new Date(Date.now() - 2000);
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: emulatorHost,
      port: emulatorPort,
      rules: fs.readFileSync("./firestore.rules", "utf8"),
    },
  });
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

describe("MessHisab Firestore Security Rules", () => {
  it("denies all unauthenticated reads and writes", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.collection("users").doc("u1").get());
    await assertFails(anonDb.collection("houses").doc("h1").get());
    await assertFails(anonDb.collection("house_invites").doc("MESS26").get());
    await assertFails(
      anonDb.collection("houses").doc("h1").collection("roster").doc("current").get()
    );
    await assertFails(
      anonDb.collection("houses").doc("h1").collection("months").doc("2026-12").get()
    );
  });

  it("enforces owner-only access and schema on /users/{userId}", async () => {
    const dipuDb = testEnv.authenticatedContext("uid_dipu").firestore();
    const bayzidDb = testEnv.authenticatedContext("uid_bayzid").firestore();
    const ts = nowDate();

    await assertSucceeds(
      dipuDb.collection("users").doc("uid_dipu").set({
        userId: "uid_dipu",
        displayName: "Dipu",
        email: "dipu@example.com",
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Cross-user read/write denied
    await assertFails(bayzidDb.collection("users").doc("uid_dipu").get());
    await assertFails(
      bayzidDb.collection("users").doc("uid_dipu").update({
        displayName: "Hacked",
        updatedAt: nowDate(),
      })
    );

    // Shadow field rejected
    await assertFails(
      dipuDb.collection("users").doc("uid_dipu").update({
        role: "admin",
        updatedAt: nowDate(),
      })
    );

    // Valid activeHouseId update succeeds
    await assertSucceeds(
      dipuDb.collection("users").doc("uid_dipu").update({
        activeHouseId: "house_01",
        updatedAt: nowDate(),
      })
    );

    // List users always denied
    await assertFails(dipuDb.collection("users").get());
  });

  it("supports house creation, invite lookup, roommate join, and live 7-phone sync", async () => {
    const dipuDb = testEnv.authenticatedContext("uid_dipu").firestore();
    const bayzidDb = testEnv.authenticatedContext("uid_bayzid").firestore();
    const outsiderDb = testEnv.authenticatedContext("uid_outsider").firestore();
    const ts = nowDate();

    // 1. Dipu creates a shared house
    await assertSucceeds(
      dipuDb.collection("houses").doc("house_mess1").set({
        name: "Dipu & Friends Mess",
        joinCode: "MESS26",
        ownerId: "uid_dipu",
        memberUids: ["uid_dipu"],
        isSampleActive: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // 2. Dipu creates exact-code invite doc
    await assertSucceeds(
      dipuDb.collection("house_invites").doc("MESS26").set({
        houseId: "house_mess1",
        houseName: "Dipu & Friends Mess",
        ownerId: "uid_dipu",
        createdAt: ts,
      })
    );

    // 3. Dipu seeds roster & current month ledger
    await assertSucceeds(
      dipuDb
        .collection("houses")
        .doc("house_mess1")
        .collection("roster")
        .doc("current")
        .set({
          members: [
            { id: 1, name: "Dipu", phone: "", displayOrder: 0 },
            { id: 2, name: "Bayzid", phone: "", displayOrder: 1 },
          ],
          monthKeys: ["2026-12"],
          createdAt: ts,
          updatedAt: ts,
        })
    );

    await assertSucceeds(
      dipuDb
        .collection("houses")
        .doc("house_mess1")
        .collection("months")
        .doc("2026-12")
        .set({
          monthKey: "2026-12",
          meals: {
            "2026-12-26__1": {
              id: 1001,
              date: "2026-12-26",
              memberId: 1,
              lunch: 1,
              dinner: 1,
            },
          },
          bazars: {},
          deposits: {},
          createdAt: ts,
          updatedAt: ts,
        })
    );

    // 4. Before joining, Bayzid can look up invite by exact code (not list!)
    await assertSucceeds(bayzidDb.collection("house_invites").doc("MESS26").get());
    await assertFails(bayzidDb.collection("house_invites").get());

    // Before joining, Bayzid CANNOT read house, roster, or month ledger
    await assertFails(bayzidDb.collection("houses").doc("house_mess1").get());
    await assertFails(
      bayzidDb
        .collection("houses")
        .doc("house_mess1")
        .collection("months")
        .doc("2026-12")
        .get()
    );

    // 5. Malicious join trying to evict Dipu or add a third party is DENIED
    await assertFails(
      bayzidDb.collection("houses").doc("house_mess1").update({
        memberUids: ["uid_bayzid"],
        updatedAt: nowDate(),
      })
    );
    await assertFails(
      bayzidDb.collection("houses").doc("house_mess1").update({
        memberUids: ["uid_dipu", "uid_bayzid", "uid_outsider"],
        updatedAt: nowDate(),
      })
    );

    // 6. Valid self-join adds ONLY Bayzid and preserves Dipu -> SUCCEEDS
    await assertSucceeds(
      bayzidDb.collection("houses").doc("house_mess1").update({
        memberUids: ["uid_dipu", "uid_bayzid"],
        updatedAt: nowDate(),
      })
    );

    // 7. After joining, Bayzid immediately reads & updates shared roster and monthly ledger!
    await assertSucceeds(bayzidDb.collection("houses").doc("house_mess1").get());
    await assertSucceeds(
      bayzidDb
        .collection("houses")
        .where("memberUids", "array-contains", "uid_bayzid")
        .get()
    );
    // Unfiltered list on houses is denied
    await assertFails(bayzidDb.collection("houses").get());

    await assertSucceeds(
      bayzidDb
        .collection("houses")
        .doc("house_mess1")
        .collection("roster")
        .doc("current")
        .get()
    );
    await assertSucceeds(
      bayzidDb
        .collection("houses")
        .doc("house_mess1")
        .collection("months")
        .doc("2026-12")
        .update({
          "meals.2026-12-26__2": {
            id: 1002,
            date: "2026-12-26",
            memberId: 2,
            lunch: 1,
            dinner: 0.5,
          },
          updatedAt: nowDate(),
        })
    );

    // List on roster and months is always disabled (single-doc get only)
    await assertFails(
      bayzidDb.collection("houses").doc("house_mess1").collection("roster").get()
    );
    await assertFails(
      bayzidDb.collection("houses").doc("house_mess1").collection("months").get()
    );

    // 8. Outsider remains blocked from all house data
    await assertFails(outsiderDb.collection("houses").doc("house_mess1").get());
    await assertFails(
      outsiderDb
        .collection("houses")
        .doc("house_mess1")
        .collection("months")
        .doc("2026-12")
        .get()
    );
    await assertFails(
      outsiderDb
        .collection("houses")
        .doc("house_mess1")
        .collection("months")
        .doc("2026-12")
        .update({
          "meals.2026-12-26__99": { id: 99, date: "2026-12-26", memberId: 99, lunch: 1, dinner: 1 },
          updatedAt: nowDate(),
        })
    );
  });

  it("rejects immutable field mutations and future timestamps", async () => {
    const dipuDb = testEnv.authenticatedContext("uid_dipu").firestore();
    const ts = nowDate();
    const futureTs = new Date(Date.now() + 3600_000);

    // Future createdAt rejected
    await assertFails(
      dipuDb.collection("houses").doc("house_future").set({
        name: "Future House",
        joinCode: "FUTR99",
        ownerId: "uid_dipu",
        memberUids: ["uid_dipu"],
        isSampleActive: false,
        createdAt: futureTs,
        updatedAt: futureTs,
      })
    );

    // Valid create then try mutating immutable joinCode / ownerId
    await assertSucceeds(
      dipuDb.collection("houses").doc("house_ok").set({
        name: "Mess Ok",
        joinCode: "OK2026",
        ownerId: "uid_dipu",
        memberUids: ["uid_dipu"],
        isSampleActive: false,
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertFails(
      dipuDb.collection("houses").doc("house_ok").update({
        joinCode: "HACKED",
        updatedAt: nowDate(),
      })
    );
    await assertFails(
      dipuDb.collection("houses").doc("house_ok").update({
        ownerId: "uid_other",
        updatedAt: nowDate(),
      })
    );
  });
});
