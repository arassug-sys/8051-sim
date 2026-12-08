const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_8051";
const BOB_UID = "bob_8051";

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

test("Unauthenticated user: cannot list, get, create, update, or delete programs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("programs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("programs").doc("prog1").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("programs").doc("prog1").set({
      userId: ALICE_UID,
      title: "LED Blink",
      code: "ORG 0000H\nEND",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("programs").doc("prog1").delete());
});

test("Authenticated owner: valid Kotlin create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const programsRef = aliceDb.collection("users").doc(ALICE_UID).collection("programs");
  const created = new Date(Date.now() - 10000);

  // Empty collection list succeeds
  await assertSucceeds(programsRef.orderBy("updatedAt", "desc").get());

  // Create program (mirrors ProgramRepository.createProgram)
  await assertSucceeds(
    programsRef.doc("prog_1").set({
      userId: ALICE_UID,
      title: "PWM Generator",
      code: "ORG 0000H\nSETB P1.0\nEND",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List non-empty collection
  await assertSucceeds(programsRef.orderBy("updatedAt", "desc").get());

  // Partial update (mirrors ProgramRepository.updateProgram)
  await assertSucceeds(
    programsRef.doc("prog_1").update({
      title: "PWM Generator v2",
      code: "ORG 0000H\nCPL P1.0\nEND",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete program (mirrors ProgramRepository.deleteProgram)
  await assertSucceeds(programsRef.doc("prog_1").delete());
});

test("Authenticated owner: rejects shadow fields, @DocumentId id field, immutable mutations, and invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const programsRef = aliceDb.collection("users").doc(ALICE_UID).collection("programs");
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    programsRef.doc("prog_1").set({
      userId: ALICE_UID,
      title: "Adder",
      code: "ORG 0000H\nADD A, #05H\nEND",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject extra `id` field matching @DocumentId trap
  await assertFails(
    programsRef.doc("prog_2").set({
      id: "prog_2",
      userId: ALICE_UID,
      title: "Bad ID",
      code: "ORG 0000H\nEND",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject shadow extra field on create & update
  await assertFails(
    programsRef.doc("prog_3").set({
      userId: ALICE_UID,
      title: "Shadow",
      code: "ORG 0000H\nEND",
      isVerified: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    programsRef.doc("prog_1").update({
      title: "Updated",
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt or userId tampering on update
  await assertFails(
    programsRef.doc("prog_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    programsRef.doc("prog_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    programsRef.doc("prog_4").set({
      userId: ALICE_UID,
      title: "Future",
      code: "ORG 0000H\nEND",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  // Reject empty or oversized title (> 80 chars)
  await assertFails(
    programsRef.doc("prog_5").set({
      userId: ALICE_UID,
      title: "",
      code: "ORG 0000H\nEND",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    programsRef.doc("prog_6").set({
      userId: ALICE_UID,
      title: "A".repeat(81),
      code: "ORG 0000H\nEND",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject identity spoofing in userId field
  await assertFails(
    programsRef.doc("prog_7").set({
      userId: BOB_UID,
      title: "Spoof",
      code: "ORG 0000H\nEND",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation: Alice cannot list, read, write, update, or delete Bob's programs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("programs").doc("bob_prog").set({
      userId: BOB_UID,
      title: "Bob Private Lab",
      code: "ORG 0000H\nMOV P1, #55H\nEND",
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb.collection("users").doc(BOB_UID).collection("programs");

  await assertFails(bobRef.get());
  await assertFails(bobRef.doc("bob_prog").get());
  await assertFails(bobRef.doc("bob_prog").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobRef.doc("bob_prog").delete());
  await assertFails(
    bobRef.doc("injected").set({
      userId: ALICE_UID,
      title: "Injected",
      code: "ORG 0000H\nEND",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
