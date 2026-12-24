const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_01";
const BOB_UID = "bob_student_02";
const COUNSELOR_EMAIL = "2400001029@webmail.uad.ac.id";
const COUNSELOR_UID = "counselor_main_01";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("schedules").get());
  await assertFails(unauthDb.collection("education_modules").get());
  await assertFails(unauthDb.collection("shared_wellness").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("moods").get()
  );
});

test("User profile isolation and privilege escalation guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.ac.id",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@student.ac.id",
    email_verified: true,
  }).firestore();
  const now = pastDate();

  // Alice creates her own konseli profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Mahasiswa",
      email: "alice@student.ac.id",
      faculty: "Psikologi",
      role: "konseli",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot create a profile claiming role konselor
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "konselor",
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Email spoofing attack without email_verified=true is rejected for counselor actions", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: COUNSELOR_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("education_modules").doc("mod_spoof").set({
      title: "Fake Module",
      category: "Kecemasan",
      summary: "Summary text here",
      content: "Long enough content for validation",
      mediaType: "article",
      durationMinutes: 5,
      authorName: "Spoof",
      authorId: "spoof_uid",
      published: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Private mood tracker is strictly isolated to student UID even against Counselor", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@student.ac.id",
    email_verified: true,
  }).firestore();
  const counselorDb = testEnv.authenticatedContext(COUNSELOR_UID, {
    email: COUNSELOR_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("moods")
      .doc("mood_1")
      .set({
        userId: ALICE_UID,
        moodLevel: 3,
        moodLabel: "Cukup Tenang",
        emotions: ["Lelah", "Berharap"],
        journalNote: "Catatan pribadi menjelang UTS.",
        energyLevel: 3,
        sleepHours: 6,
        sharedToCounselor: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Counselor CANNOT read Alice's private mood collection
  await assertFails(
    counselorDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("moods")
      .doc("mood_1")
      .get()
  );
  await assertFails(
    counselorDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("moods")
      .get()
  );

  // Alice explicitly shares via "Bagikan ke Konselor" -> writes to shared_wellness
  await assertSucceeds(
    aliceDb.collection("shared_wellness").doc("share_1").set({
      studentId: ALICE_UID,
      studentName: "Alice Mahasiswa",
      shareType: "mood",
      title: "Mood Check-in: Cukup Tenang",
      summary: "Catatan pribadi menjelang UTS.",
      moodLevel: 3,
      emotions: ["Lelah", "Berharap"],
      counselorAcknowledged: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Counselor CAN read shared_wellness and acknowledge it
  await assertSucceeds(
    counselorDb.collection("shared_wellness").doc("share_1").get()
  );
  await assertSucceeds(
    counselorDb.collection("shared_wellness").doc("share_1").update({
      counselorAcknowledged: true,
      counselorFeedback: "Terima kasih sudah berbagi, kita bahas di sesi ya.",
      updatedAt: pastDate(1000),
    })
  );
});

test("Chat room & messages: student owns their room, counselor can reply, other student denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const counselorDb = testEnv.authenticatedContext(COUNSELOR_UID, {
    email: COUNSELOR_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc(ALICE_UID).set({
      studentId: ALICE_UID,
      studentName: "Alice",
      lastMessage: "Halo Bu Konselor",
      lastSenderRole: "konseli",
      unreadByCounselor: 1,
      unreadByStudent: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(ALICE_UID)
      .collection("messages")
      .doc("msg_1")
      .set({
        studentId: ALICE_UID,
        senderId: ALICE_UID,
        senderName: "Alice",
        senderRole: "konseli",
        text: "Halo Bu Konselor, saya ingin berdiskusi.",
        mediaType: "text",
        createdAt: now,
      })
  );

  // Student can save AI chatbot assistant reply in their own room
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(ALICE_UID)
      .collection("messages")
      .doc("msg_bot_1")
      .set({
        studentId: ALICE_UID,
        senderId: ALICE_UID,
        senderName: "Asisten Konseling Rilassati",
        senderRole: "assistant",
        text: "Halo Alice, yuk mulai dari langkah paling kecil selama 5 menit saja.",
        mediaType: "text",
        createdAt: pastDate(1500),
      })
  );

  // Student cannot impersonate counselor role in message
  await assertFails(
    aliceDb
      .collection("chats")
      .doc(ALICE_UID)
      .collection("messages")
      .doc("msg_spoof")
      .set({
        studentId: ALICE_UID,
        senderId: ALICE_UID,
        senderName: "Alice",
        senderRole: "konselor",
        text: "Impersonated",
        mediaType: "text",
        createdAt: now,
      })
  );

  // Counselor can read and reply
  await assertSucceeds(
    counselorDb.collection("chats").doc(ALICE_UID).collection("messages").get()
  );
  await assertSucceeds(
    counselorDb
      .collection("chats")
      .doc(ALICE_UID)
      .collection("messages")
      .doc("msg_2")
      .set({
        studentId: ALICE_UID,
        senderId: COUNSELOR_UID,
        senderName: "Konselor Kampus",
        senderRole: "konselor",
        text: "Halo Alice, silakan ceritakan yang kamu rasakan.",
        mediaType: "text",
        createdAt: pastDate(1000),
      })
  );

  // Bob cannot access Alice's chat room or write assistant message in Alice's room
  await assertFails(bobDb.collection("chats").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("chats").doc(ALICE_UID).collection("messages").get()
  );
  await assertFails(
    bobDb
      .collection("chats")
      .doc(ALICE_UID)
      .collection("messages")
      .doc("msg_bob_bot")
      .set({
        studentId: ALICE_UID,
        senderId: BOB_UID,
        senderName: "Asisten Konseling Rilassati",
        senderRole: "assistant",
        text: "Cross user write should fail",
        mediaType: "text",
        createdAt: now,
      })
  );
});

test("Schedules: student creates PENDING, cancels own; counselor confirms; unfiltered list fails for student", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const counselorDb = testEnv.authenticatedContext(COUNSELOR_UID, {
    email: COUNSELOR_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("schedules").doc("sched_1").set({
      userId: ALICE_UID,
      studentName: "Alice",
      counselorName: "Konselor RuangTenang",
      topic: "Kecemasan menghadapi skripsi",
      sessionMode: "Video Call",
      scheduledDate: "2026-12-10",
      timeSlot: "10:00 WIB",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds for student; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("schedules").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("schedules").get());

  // Student cannot self-confirm
  await assertFails(
    aliceDb.collection("schedules").doc("sched_1").update({
      status: "CONFIRMED",
      updatedAt: pastDate(1000),
    })
  );

  // Counselor confirms
  await assertSucceeds(
    counselorDb.collection("schedules").doc("sched_1").update({
      status: "CONFIRMED",
      counselorNote: "Link pertemuan sudah disiapkan.",
      updatedAt: pastDate(1000),
    })
  );

  // Student can cancel confirmed schedule
  await assertSucceeds(
    aliceDb.collection("schedules").doc("sched_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );
});

test("Education modules: published query succeeds for student, write restricted to counselor", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const counselorDb = testEnv.authenticatedContext(COUNSELOR_UID, {
    email: COUNSELOR_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate();

  await assertSucceeds(
    counselorDb.collection("education_modules").doc("mod_1").set({
      title: "Mengelola Kecemasan Akademik",
      category: "Kecemasan",
      summary: "Panduan praktis teknik pernapasan 4-7-8.",
      content: "Tarik napas 4 detik, tahan 7 detik, hembuskan 8 detik secara perlahan.",
      mediaType: "article",
      durationMinutes: 5,
      authorName: "Konselor RuangTenang",
      authorId: COUNSELOR_UID,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("education_modules")
      .where("published", "==", true)
      .get()
  );
  await assertFails(aliceDb.collection("education_modules").get());
  await assertFails(
    aliceDb.collection("education_modules").doc("mod_hack").set({
      title: "Hack",
      category: "Kecemasan",
      summary: "Summary",
      content: "Long enough content",
      mediaType: "article",
      durationMinutes: 5,
      authorName: "Alice",
      authorId: ALICE_UID,
      published: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
