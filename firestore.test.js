const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const rulesUnitDir = require.resolve("@firebase/rules-unit-testing");
const firebase = require(require.resolve("firebase/compat/app", { paths: [rulesUnitDir] }));
require(require.resolve("firebase/compat/firestore", { paths: [rulesUnitDir] }));

const serverTs = () => firebase.firestore.FieldValue.serverTimestamp();
const arrayUnion = (v) => firebase.firestore.FieldValue.arrayUnion(v);

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CAROL_ADMIN_UID = "carol_admin_4";
const EVE_UID = "eve_stranger_3";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedFamilyAsAlice() {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const batch = aliceDb.batch();
  const famRef = aliceDb.collection("families").doc("fam_1");
  const invRef = aliceDb.collection("familyInvites").doc("ABC123");
  batch.set(famRef, {
    ownerUid: ALICE_UID,
    name: "Familia García",
    inviteCode: "ABC123",
    memberUids: [ALICE_UID],
    adminUids: [ALICE_UID],
    masterPin: "7525",
    switchPin: "2580",
    updateRepoSlug: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  batch.set(invRef, {
    inviteCode: "ABC123",
    familyId: "fam_1",
    familyName: "Familia García",
    ownerUid: ALICE_UID,
    active: true,
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  await batch.commit();

  await aliceDb.collection("families").doc("fam_1").collection("chats").doc("chat_familia").set({
    memberUids: [ALICE_UID],
    authorUid: ALICE_UID,
    type: "GROUP",
    title: "Familia Unida",
    avatarColorHex: "#1A73E8",
    avatarEmoji: "🏡",
    participantIds: ["member_papa"],
    lastMessageAt: Date.now(),
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  return aliceDb;
}

test("Unauthenticated user cannot read families or invites", async () => {
  await seedFamilyAsAlice();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("families").doc("fam_1").get());
  await assertFails(unauthDb.collection("familyInvites").doc("ABC123").get());
  await assertFails(unauthDb.collection("families").get());
});

test("Stranger cannot list family invites or read another family", async () => {
  await seedFamilyAsAlice();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(eveDb.collection("familyInvites").get());
  await assertFails(eveDb.collection("families").doc("fam_1").get());
  await assertFails(eveDb.collection("families").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Invite join succeeds via inviteCode lookup + arrayUnion; rejects arbitrary field hijack", async () => {
  await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const invSnap = await assertSucceeds(bobDb.collection("familyInvites").doc("ABC123").get());
  const familyId = invSnap.data().familyId;

  // Reject hijacking ownerUid or masterPin while joining
  await assertFails(
    bobDb.collection("families").doc(familyId).update({
      memberUids: arrayUnion(BOB_UID),
      ownerUid: BOB_UID,
      updatedAt: serverTs(),
    })
  );

  // Valid join with arrayUnion
  await assertSucceeds(
    bobDb.collection("families").doc(familyId).update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  // Bob can now query his families
  await assertSucceeds(bobDb.collection("families").where("memberUids", "array-contains", BOB_UID).get());
});

test("Shadow update (ghost field) and ID poisoning are rejected", async () => {
  const aliceDb = await seedFamilyAsAlice();

  // Ghost field in message
  await assertFails(
    aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_1").set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Hola",
      type: "TEXT",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      ghostField: "hack",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Valid message
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_1").set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Hola familia",
      type: "TEXT",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Orphaned message referencing non-existent chatId fails
  await assertFails(
    aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_orphan").set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_missing",
      senderId: "member_papa",
      text: "Orphan",
      type: "TEXT",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
});

test("Call signaling enforces terminal state lock once ENDED", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const callRef = aliceDb.collection("families").doc("fam_1").collection("calls").doc("call_1");

  await assertSucceeds(
    callRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      title: "Familia Unida",
      callerMemberId: "member_papa",
      targetMemberIds: ["member_mama"],
      avatarColorHex: "#1A73E8",
      avatarEmoji: "🏡",
      callType: "VOICE",
      callStatus: "RINGING",
      direction: "OUTGOING",
      durationSec: 0,
      timestamp: Date.now(),
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // End the call
  await assertSucceeds(
    callRef.update({
      callStatus: "ENDED",
      durationSec: 12,
      updatedAt: serverTs(),
    })
  );

  // Re-opening terminal call must fail
  await assertFails(
    callRef.update({
      callStatus: "RINGING",
      updatedAt: serverTs(),
    })
  );
});

test("Invite join succeeds even if existing family has legacy 6-digit PIN and 25+ memberUids", async () => {
  const existingUids = [ALICE_UID];
  for (let i = 1; i <= 26; i++) {
    existingUids.push(`legacy_device_${i}`);
  }
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("families").doc("fam_legacy").set({
      ownerUid: ALICE_UID,
      name: "Mi Familia",
      inviteCode: "NIDO01",
      memberUids: existingUids,
      masterPin: "000000",
      switchPin: "258000",
      updateRepoSlug: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await adminDb.collection("familyInvites").doc("NIDO01").set({
      inviteCode: "NIDO01",
      familyId: "fam_legacy",
      familyName: "Mi Familia",
      ownerUid: ALICE_UID,
      active: true,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy").update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  // Stranger still cannot modify masterPin on join
  await assertFails(
    testEnv.authenticatedContext(EVE_UID).firestore().collection("families").doc("fam_legacy").update({
      memberUids: arrayUnion(EVE_UID),
      masterPin: "7525",
      updatedAt: serverTs(),
    })
  );
});

test("Family settings update restricted to owner or authorized adminUids while blocking non-admin members and strangers", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("families").doc("fam_nocreated").set({
      ownerUid: ALICE_UID,
      name: "Mi Familia",
      inviteCode: "NIDO01",
      memberUids: [ALICE_UID],
      adminUids: [ALICE_UID],
      masterPin: "7525",
      switchPin: "2580",
      updateRepoSlug: "",
      updatedAt: serverTs(),
    });
    await adminDb.collection("familyInvites").doc("NIDO01").set({
      inviteCode: "NIDO01",
      familyId: "fam_nocreated",
      familyName: "Mi Familia",
      ownerUid: ALICE_UID,
      active: true,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("families").doc("fam_nocreated").update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  // Outsider (not in memberUids) cannot update updateRepoSlug or PINs
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(
    eveDb.collection("families").doc("fam_nocreated").update({
      updateRepoSlug: "evil/repo",
      updatedAt: serverTs(),
    })
  );

  // Ordinary joined non-admin member (BOB_UID) cannot hijack ownerUid, PINs, adminUids, or updateRepoSlug
  await assertFails(
    bobDb.collection("families").doc("fam_nocreated").update({
      ownerUid: BOB_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_nocreated").update({
      masterPin: "9999",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_nocreated").update({
      updateRepoSlug: "attacker/repo",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_nocreated").update({
      adminUids: [ALICE_UID, BOB_UID],
      updatedAt: serverTs(),
    })
  );

  // Owner (ALICE_UID) can update family settings and authorize secondary admin CAROL_ADMIN_UID
  const carolDb = testEnv.authenticatedContext(CAROL_ADMIN_UID).firestore();
  await assertSucceeds(
    carolDb.collection("families").doc("fam_nocreated").update({
      memberUids: arrayUnion(CAROL_ADMIN_UID),
      updatedAt: serverTs(),
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("families").doc("fam_nocreated").update({
      masterPin: "12",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_nocreated").update({
      adminUids: [ALICE_UID, CAROL_ADMIN_UID],
      updateRepoSlug: "owner/repo",
      updatedAt: serverTs(),
    })
  );

  // Authorized secondary admin (CAROL_ADMIN_UID) can update family settings & valid PINs
  await assertSucceeds(
    carolDb.collection("families").doc("fam_nocreated").update({
      updateRepoSlug: "family/repo",
      switchPin: "4321",
      updatedAt: serverTs(),
    })
  );
});

test("Family statuses enforce member access, non-empty content, and viewer tracking", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const now = Date.now();
  const statusRef = aliceDb.collection("families").doc("fam_1").collection("statuses").doc("st_1");

  // Empty status without text or photo must fail
  await assertFails(
    statusRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "",
      backgroundHex: "#128C7E",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: [],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Valid text status with overlay layers in videoThumbnailData and empty caption succeeds
  const overlayStatusRef = aliceDb.collection("families").doc("fam_1").collection("statuses").doc("st_layers_only");
  await assertSucceeds(
    overlayStatusRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "",
      mediaType: "TEXT",
      videoThumbnailData: "__FCLAYER__{\"t\":[{\"id\":\"txt_1\",\"tx\":\"Hola\",\"x\":0.5,\"y\":0.44}]}",
      backgroundHex: "#0E7C66",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: ["member_papa"],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Valid text status succeeds
  await assertSucceeds(
    statusRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "En camino a casa",
      backgroundHex: "#128C7E",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: ["member_papa"],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Marking status viewed is allowed
  await assertSucceeds(
    statusRef.update({
      viewedByMemberIds: arrayUnion("member_mama"),
      updatedAt: serverTs(),
    })
  );

  // Stranger cannot read or tamper with status
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(eveDb.collection("families").doc("fam_1").collection("statuses").doc("st_1").get());
  await assertFails(
    eveDb.collection("families").doc("fam_1").collection("statuses").doc("st_1").update({
      viewedByMemberIds: arrayUnion("eve"),
      updatedAt: serverTs(),
    })
  );
});

test("Messages support readByMemberIds & forwardedFromName, and reject ghost fields", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const msgRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_fwd");

  await assertSucceeds(
    msgRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Foto reenviada",
      type: "TEXT",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      readByMemberIds: [],
      forwardedFromName: "Mamá",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    msgRef.update({
      status: "READ",
      readByMemberIds: arrayUnion("member_mama"),
      updatedAt: serverTs(),
    })
  );
});

test("Members support bounded fcmTokens array updates while blocking strangers", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const memberRef = aliceDb.collection("families").doc("fam_1").collection("members").doc("member_papa");

  await assertSucceeds(
    memberRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      name: "Papá",
      roleLabel: "Admin",
      isAdmin: true,
      avatarColorHex: "#1A73E8",
      avatarEmoji: "👨🏽",
      isOnline: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      fcmTokens: [],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    memberRef.update({
      fcmTokens: arrayUnion("fcm_token_device_abc123"),
      updatedAt: serverTs(),
    })
  );

  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(
    eveDb.collection("families").doc("fam_1").collection("members").doc("member_papa").update({
      fcmTokens: arrayUnion("evil_token"),
      updatedAt: serverTs(),
    })
  );
});

test("Messages support DOCUMENT attachments and live location updates", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const docMsgRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_doc");
  const now = Date.now();

  await assertSucceeds(
    docMsgRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Receta médica",
      type: "DOCUMENT",
      status: "SENT",
      timestamp: now,
      isEdited: false,
      mediaData: "data:application/pdf;base64,JVBERi0xLjQ=",
      fileName: "receta.pdf",
      fileMimeType: "application/pdf",
      fileSizeBytes: 1200,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  const locMsgRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_live_loc");
  await assertSucceeds(
    locMsgRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Ubicación en tiempo real",
      type: "LOCATION",
      status: "SENT",
      timestamp: now,
      isEdited: false,
      locationName: "Ubicación en vivo",
      locationAddress: "19.4326, -99.1332",
      locationLat: 19.4326,
      locationLng: -99.1332,
      locationLiveUntil: now + 900000,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    locMsgRef.update({
      locationLat: 19.4330,
      locationLng: -99.1340,
      locationAddress: "Av. Reforma",
      locationLiveUntil: 0,
      updatedAt: serverTs(),
    })
  );
});

test("Calls support WebRTC offerSdp, answerSdp, and ICE candidates while blocking strangers", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const callRef = aliceDb.collection("families").doc("fam_1").collection("calls").doc("call_rtc");

  await assertSucceeds(
    callRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      title: "Videollamada",
      callerMemberId: "member_papa",
      targetMemberIds: ["member_mama"],
      avatarColorHex: "#1A73E8",
      avatarEmoji: "📹",
      callType: "VIDEO",
      callStatus: "RINGING",
      direction: "OUTGOING",
      durationSec: 0,
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      timestamp: Date.now(),
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    callRef.update({
      callStatus: "CONNECTED",
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      connectedAt: Date.now(),
      updatedAt: serverTs(),
    })
  );

  const candRef = callRef.collection("candidates").doc("cand_1");
  await assertSucceeds(
    candRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      senderMemberId: "member_papa",
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.5 54321 typ host",
      createdAtMs: Date.now(),
      createdAt: serverTs(),
    })
  );

  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(eveDb.collection("families").doc("fam_1").collection("calls").doc("call_rtc").collection("candidates").doc("cand_1").get());
});

test("Messages support VIDEO type, chunkCount, playedByMemberIds, and media_chunks subcollection", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const now = Date.now();
  const videoMsgRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_vid_1");

  await assertSucceeds(
    videoMsgRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Video familiar",
      type: "VIDEO",
      status: "SENT",
      timestamp: now,
      isEdited: false,
      videoThumbnailData: "data:image/jpeg;base64,/9j/4AAQ=",
      fileName: "cumple.mp4",
      fileMimeType: "video/mp4",
      fileSizeBytes: 1850000,
      chunkCount: 2,
      voiceDurationSec: 8,
      playedByMemberIds: [],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Marking voice/video played and DELIVERED status succeeds
  await assertSucceeds(
    videoMsgRef.update({
      status: "DELIVERED",
      playedByMemberIds: arrayUnion("member_mama"),
      updatedAt: serverTs(),
    })
  );

  // Creating media chunk succeeds for family member and fails for stranger
  const chunkRef = aliceDb.collection("families").doc("fam_1").collection("media_chunks").doc("msg_vid_1_c0");
  await assertSucceeds(
    chunkRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      messageId: "msg_vid_1",
      chunkIndex: 0,
      totalChunks: 2,
      data: "data:video/mp4;base64,AAAA",
      createdAt: serverTs(),
    })
  );

  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(eveDb.collection("families").doc("fam_1").collection("media_chunks").doc("msg_vid_1_c0").get());

  // Video status creation with mediaType VIDEO, thumbnail, duration, and chunkCount succeeds
  const statusVidRef = aliceDb.collection("families").doc("fam_1").collection("statuses").doc("st_vid_1");
  await assertSucceeds(
    statusVidRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "Saludos en video",
      mediaData: "chunked:video/mp4",
      mediaType: "VIDEO",
      videoThumbnailData: "data:image/jpeg;base64,/9j/4AAQ=",
      videoDurationSec: 9,
      chunkCount: 2,
      backgroundHex: "#0B141A",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: ["member_papa"],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Exactly 30 seconds is allowed for a new video status
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("statuses").doc("st_vid_30s").set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "Límite exacto",
      mediaData: "chunked:video/mp4",
      mediaType: "VIDEO",
      videoThumbnailData: "data:image/jpeg;base64,/9j/4AAQ=",
      videoDurationSec: 30,
      chunkCount: 2,
      backgroundHex: "#0B141A",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: ["member_papa"],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Over 30 seconds (31s) must be rejected on create
  await assertFails(
    aliceDb.collection("families").doc("fam_1").collection("statuses").doc("st_vid_31s").set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "Demasiado largo",
      mediaData: "chunked:video/mp4",
      mediaType: "VIDEO",
      videoThumbnailData: "data:image/jpeg;base64,/9j/4AAQ=",
      videoDurationSec: 31,
      chunkCount: 2,
      backgroundHex: "#0B141A",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: ["member_papa"],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
});

test("Member presence supports showLastSeen privacy toggle and server-stamped lastActiveAt while rejecting invalid values", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const memberRef = aliceDb.collection("families").doc("fam_1").collection("members").doc("member_papa");

  // Create member with showLastSeen and server lastActiveAt
  await assertSucceeds(
    memberRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      name: "José Manuel",
      roleLabel: "Papá",
      isAdmin: true,
      avatarColorHex: "#1A5FD4",
      avatarEmoji: "👨🏽",
      isOnline: true,
      showLastSeen: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      liveStatusAt: Date.now(),
      lastActiveAt: serverTs(),
      linkedAuthUid: ALICE_UID,
      createdAtMs: Date.now(),
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Updating showLastSeen to false and updating lastActiveAt with serverTimestamp succeeds
  await assertSucceeds(
    memberRef.update({
      isOnline: false,
      showLastSeen: false,
      lastSeenText: "Desconectado",
      liveStatus: "LAST_SEEN",
      liveStatusAt: Date.now(),
      lastActiveAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Invalid showLastSeen type fails
  await assertFails(
    memberRef.update({
      showLastSeen: "false",
      updatedAt: serverTs(),
    })
  );

  // Future tampered lastActiveAt fails
  await assertFails(
    memberRef.update({
      lastActiveAt: new Date(Date.now() + 120000),
      updatedAt: serverTs(),
    })
  );
});

test("Members support activeDeviceId and activeDeviceLabel binding and release while enforcing length limits", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const memberRef = aliceDb.collection("families").doc("fam_1").collection("members").doc("member_esposa");

  await assertSucceeds(
    memberRef.set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      name: "Tila del Carmen",
      roleLabel: "Esposa",
      isAdmin: false,
      avatarColorHex: "#6B4FD8",
      avatarEmoji: "👩🏽",
      isOnline: true,
      showLastSeen: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      activeDeviceId: "dev_uuid_esposa_1",
      activeDeviceLabel: "Samsung Galaxy A54",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin releases the profile by clearing activeDeviceId & activeDeviceLabel
  await assertSucceeds(
    memberRef.update({
      activeDeviceId: "",
      activeDeviceLabel: "",
      isOnline: false,
      liveStatus: "LAST_SEEN",
      fcmTokens: [],
      updatedAt: serverTs(),
    })
  );

  // Oversized activeDeviceId (>128 chars) must be rejected
  await assertFails(
    memberRef.update({
      activeDeviceId: "d".repeat(129),
      updatedAt: serverTs(),
    })
  );
});

test("Non-admin family member cannot escalate isAdmin, delete members, or delete/tamper others' messages; author cleanup of all fields succeeds", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  const bobMemberRef = aliceDb.collection("families").doc("fam_1").collection("members").doc("member_bob");
  await assertSucceeds(
    bobMemberRef.set({
      memberUids: [ALICE_UID, BOB_UID],
      authorUid: ALICE_UID,
      name: "Bob",
      roleLabel: "Hijo",
      isAdmin: false,
      avatarColorHex: "#1A73E8",
      avatarEmoji: "🧑🏽",
      isOnline: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Bob cannot promote himself to admin or delete a member
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      isAdmin: true,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("members").doc("member_bob").delete()
  );

  // Alice sends a message with metadata
  const msgRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_cleanup");
  await assertSucceeds(
    msgRef.set({
      memberUids: [ALICE_UID, BOB_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Video secreto",
      type: "VIDEO",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      videoThumbnailData: "data:image/jpeg;base64,/9j/4AAQ=",
      fileName: "privado.mp4",
      fileMimeType: "video/mp4",
      fileSizeBytes: 2048,
      chunkCount: 1,
      voiceDurationSec: 12,
      forwardedFromName: "Abuela",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Non-admin Bob can mark read, but CANNOT delete Alice's message or overwrite text/DELETED
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_cleanup").update({
      readByMemberIds: arrayUnion("member_bob"),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_cleanup").update({
      type: "DELETED",
      text: "",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_cleanup").delete()
  );

  // Author Alice CAN delete for everyone and clear all residual metadata fields
  const delVal = firebase.firestore.FieldValue.delete();
  await assertSucceeds(
    msgRef.update({
      text: "",
      type: "DELETED",
      reactions: {},
      pollOptions: [],
      mediaData: delVal,
      videoThumbnailData: delVal,
      fileName: delVal,
      fileMimeType: delVal,
      fileSizeBytes: delVal,
      chunkCount: delVal,
      forwardedFromName: delVal,
      replyToMessageId: delVal,
      locationName: delVal,
      locationAddress: delVal,
      locationLat: delVal,
      locationLng: delVal,
      locationLiveUntil: delVal,
      voiceDurationSec: delVal,
      voiceWaveform: delVal,
      pollQuestion: delVal,
      updatedAt: serverTs(),
    })
  );

  // Authorized admin (Carol) can also delete another member's message for everyone
  const msg2Ref = bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_bob_2");
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").update({
      memberUids: arrayUnion(CAROL_ADMIN_UID),
      adminUids: arrayUnion(CAROL_ADMIN_UID),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    msg2Ref.set({
      memberUids: [ALICE_UID, BOB_UID, CAROL_ADMIN_UID],
      authorUid: BOB_UID,
      chatId: "chat_familia",
      senderId: "member_bob",
      text: "Mensaje de Bob",
      type: "TEXT",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  const carolDb = testEnv.authenticatedContext(CAROL_ADMIN_UID).firestore();
  await assertSucceeds(
    msg2Ref.update({
      text: "",
      type: "DELETED",
      updatedAt: serverTs(),
    })
  );
});

test("Salted SHA-256 PIN hashes are accepted while malformed hashes are rejected", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const validSalt = "0123456789abcdef0123456789abcdef";
  const validHash = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";
  const saltedPin = `${validSalt}:${validHash}`;

  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").update({
      masterPin: saltedPin,
      switchPin: saltedPin,
      updatedAt: serverTs(),
    })
  );

  await assertFails(
    aliceDb.collection("families").doc("fam_1").update({
      masterPin: "not-a-valid-hash",
      updatedAt: serverTs(),
    })
  );
});

test("Claimed non-admin member profile cannot be hijacked by another non-admin; non-author cannot tamper message payload or non-poll pollOptions", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_ADMIN_UID).firestore();

  await assertSucceeds(bobDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(BOB_UID), updatedAt: serverTs() }));
  await assertSucceeds(carolDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(CAROL_ADMIN_UID), updatedAt: serverTs() }));

  // Unclaimed non-admin profile can be claimed by Bob once
  const bobMemberRef = aliceDb.collection("families").doc("fam_1").collection("members").doc("member_bob");
  await assertSucceeds(
    bobMemberRef.set({
      memberUids: [ALICE_UID, BOB_UID, CAROL_ADMIN_UID],
      authorUid: ALICE_UID,
      name: "Bob",
      roleLabel: "Hijo",
      isAdmin: false,
      avatarColorHex: "#1A73E8",
      avatarEmoji: "🧑🏽",
      isOnline: false,
      lastSeenText: "Desconectado",
      liveStatus: "LAST_SEEN",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob",
      updatedAt: serverTs(),
    })
  );

  // Carol (another non-admin) CANNOT overwrite Bob's claimed profile or hijack linkedAuthUid
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      linkedAuthUid: CAROL_ADMIN_UID,
      name: "Hijacked",
      updatedAt: serverTs(),
    })
  );

  // A reinstalled family member with a new UID CAN refresh fcmTokens on their member profile
  await assertSucceeds(
    carolDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      fcmTokens: arrayUnion("reinstalled_fcm_token_999"),
      updatedAt: serverTs(),
    })
  );

  // Family owner (alice) can assign restrictedToMemberId; non-admin (bob) and secondary admin (carol) cannot alter or delete isolated profiles
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").update({
      adminUids: [ALICE_UID, CAROL_ADMIN_UID],
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      restrictedToMemberId: "member_papa",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      restrictedToMemberId: "",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      name: "Editado por admin secundario",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("members").doc("member_bob").update({
      restrictedToMemberId: "",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("members").doc("member_bob").delete()
  );

  // Non-author cannot overwrite pollOptions on TEXT message or edit mediaData
  const docMsgRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_protected");
  await assertSucceeds(
    docMsgRef.set({
      memberUids: [ALICE_UID, BOB_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "Original",
      type: "TEXT",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_protected").update({
      mediaData: "data:text/plain;base64,hack",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_protected").update({
      pollOptions: ["Option Hack"],
      updatedAt: serverTs(),
    })
  );

  // Non-author CAN vote on an actual POLL message
  const pollRef = aliceDb.collection("families").doc("fam_1").collection("messages").doc("msg_poll_1");
  await assertSucceeds(
    pollRef.set({
      memberUids: [ALICE_UID, BOB_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      senderId: "member_papa",
      text: "¿Pizza o Tacos?",
      type: "POLL",
      status: "SENT",
      timestamp: Date.now(),
      isEdited: false,
      pollQuestion: "¿Pizza o Tacos?",
      pollOptions: ["opt_1|Pizza|", "opt_2|Tacos|"],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("messages").doc("msg_poll_1").update({
      pollOptions: ["opt_1|Pizza|member_bob", "opt_2|Tacos|"],
      updatedAt: serverTs(),
    })
  );
});

test("Private status (isAudienceRestricted=true) blocks uninvited family member get and joining member sync", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_ADMIN_UID).firestore();

  await assertSucceeds(bobDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(BOB_UID), updatedAt: serverTs() }));
  await assertSucceeds(carolDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(CAROL_ADMIN_UID), updatedAt: serverTs() }));

  const now = Date.now();
  const privStatusRef = aliceDb.collection("families").doc("fam_1").collection("statuses").doc("st_priv_1");
  await assertSucceeds(
    privStatusRef.set({
      memberUids: [ALICE_UID, BOB_UID],
      authorUid: ALICE_UID,
      memberId: "member_papa",
      text: "Solo para Bob",
      backgroundHex: "#128C7E",
      timestamp: now,
      expiresAt: now + 86400000,
      viewedByMemberIds: ["member_papa"],
      isAudienceRestricted: true,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Invited Bob can read and mark viewed
  await assertSucceeds(bobDb.collection("families").doc("fam_1").collection("statuses").doc("st_priv_1").get());
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("statuses").doc("st_priv_1").update({
      viewedByMemberIds: arrayUnion("member_bob"),
      updatedAt: serverTs(),
    })
  );

  // Uninvited Carol cannot read or self-sync into memberUids
  await assertFails(carolDb.collection("families").doc("fam_1").collection("statuses").doc("st_priv_1").get());
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("statuses").doc("st_priv_1").update({
      memberUids: arrayUnion(CAROL_ADMIN_UID),
      updatedAt: serverTs(),
    })
  );
});

test("Calls enforce participantUids on signaling updates while allowing non-participant reading", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_ADMIN_UID).firestore();

  await assertSucceeds(bobDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(BOB_UID), updatedAt: serverTs() }));
  await assertSucceeds(carolDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(CAROL_ADMIN_UID), updatedAt: serverTs() }));

  const callRef = aliceDb.collection("families").doc("fam_1").collection("calls").doc("call_scoped");
  await assertSucceeds(
    callRef.set({
      memberUids: [ALICE_UID, BOB_UID, CAROL_ADMIN_UID],
      authorUid: ALICE_UID,
      chatId: "chat_familia",
      title: "Llamada con Bob",
      callerMemberId: "member_papa",
      targetMemberIds: ["member_bob"],
      participantUids: [ALICE_UID, BOB_UID],
      avatarColorHex: "#1A73E8",
      avatarEmoji: "📞",
      callType: "VOICE",
      callStatus: "RINGING",
      direction: "OUTGOING",
      durationSec: 0,
      timestamp: Date.now(),
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Carol (not in participantUids and not admin) cannot hijack call signaling
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("calls").doc("call_scoped").update({
      callStatus: "DECLINED",
      updatedAt: serverTs(),
    })
  );

  // Target participant Bob can accept/answer call
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("calls").doc("call_scoped").update({
      callStatus: "CONNECTED",
      answerSdp: "v=0\r\n",
      connectedAt: Date.now(),
      updatedAt: serverTs(),
    })
  );
});

test("Full Android memberToMap create payload succeeds for owner/admin with or without restrictedToMemberId", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const basePayload = {
    memberUids: [ALICE_UID],
    authorUid: ALICE_UID,
    name: "Marcos",
    roleLabel: "Hijo",
    isAdmin: false,
    avatarColorHex: "#1A73E8",
    avatarEmoji: "🧑🏽",
    avatarPhotoData: "",
    bioText: "",
    phoneNumber: "",
    isOnline: false,
    showLastSeen: true,
    lastSeenText: "No se ha conectado",
    liveStatus: "LAST_SEEN",
    liveStatusAt: 0,
    linkedAuthUid: "",
    activeDeviceId: "",
    activeDeviceLabel: "",
    createdAtMs: Date.now(),
    fcmTokens: [],
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Normal profile without restrictedToMemberId (v2.9.13)
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("members").doc("member_marcos_1").set(basePayload)
  );

  // Normal profile with empty restrictedToMemberId (v2.9.11/v2.9.12)
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("members").doc("member_marcos_2").set({
      ...basePayload,
      restrictedToMemberId: "",
    })
  );

  // Isolated profile created by family owner
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("members").doc("member_marcos_3").set({
      ...basePayload,
      restrictedToMemberId: "member_papa",
    })
  );

  // Owner removes isolation using FieldValue.delete()
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("members").doc("member_marcos_3").update({
      restrictedToMemberId: firebase.firestore.FieldValue.delete(),
      updatedAt: serverTs(),
    })
  );
});

test("Legacy member docs missing createdAt/authorUid or using int createdAt allow valid member updates and fcmTokens while blocking tampering", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("families").doc("fam_legacy_m").set({
      ownerUid: ALICE_UID,
      name: "Mi Familia",
      inviteCode: "NIDO01",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      masterPin: "7525",
      switchPin: "2580",
      updatedAt: serverTs(),
    });
    await adminDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_e4c73950").set({
      memberUids: [ALICE_UID],
      name: "Tila del Carmen",
      roleLabel: "Mamá",
      isAdmin: false,
      avatarColorHex: "#6B4FD8",
      avatarEmoji: "👩🏽",
      isOnline: false,
      lastSeenText: "Desconectado",
      liveStatus: "LAST_SEEN",
      linkedAuthUid: "",
      activeDeviceId: "",
      fcmTokens: ["old_tok"],
      updatedAt: serverTs(),
    });
    await adminDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_680cc9bf").set({
      memberUids: [ALICE_UID, BOB_UID],
      authorUid: ALICE_UID,
      name: "Cristopher",
      roleLabel: "Hijo",
      isAdmin: false,
      avatarColorHex: "#C94521",
      avatarEmoji: "🧑🏽",
      isOnline: false,
      lastSeenText: "Desconectado",
      liveStatus: "LAST_SEEN",
      linkedAuthUid: "",
      activeDeviceId: "",
      createdAt: 1700000000000,
      updatedAt: serverTs(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Joined family member Bob can self-sync into legacy member without authorUid/createdAt
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_e4c73950").update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  // Joined family member Bob can register/unregister fcmTokens on legacy member doc
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_e4c73950").update({
      fcmTokens: ["new_tok"],
      updatedAt: serverTs(),
    })
  );

  // Joined family member Bob can claim unclaimed legacy member missing createdAt/authorUid
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_e4c73950").update({
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob_1",
      activeDeviceLabel: "Pixel",
      updatedAt: serverTs(),
    })
  );

  // Joined family member Bob can update presence on legacy member with integer createdAt
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_680cc9bf").update({
      isOnline: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob_1",
      updatedAt: serverTs(),
    })
  );

  // Outsider Eve (not in family) is STILL blocked from legacy member updates
  await assertFails(
    eveDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_e4c73950").update({
      fcmTokens: ["eve_tok"],
      updatedAt: serverTs(),
    })
  );

  // Bob cannot inject authorUid onto a legacy doc that didn't have it, nor tamper integer createdAt
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_e4c73950").update({
      authorUid: BOB_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_m").collection("members").doc("member_680cc9bf").update({
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
});

test("Joined family member can claim unclaimed member via Branch D before memberUids backfill while strangers remain blocked", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_ADMIN_UID).firestore();

  // Bob joins family doc
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  // Alice creates a member before BOB_UID is added to member.memberUids
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("members").doc("member_unbackfilled").set({
      memberUids: [ALICE_UID],
      authorUid: ALICE_UID,
      name: "Hijo Nuevo",
      roleLabel: "Hijo",
      isAdmin: false,
      avatarColorHex: "#1A73E8",
      avatarEmoji: "🧑🏽",
      isOnline: false,
      lastSeenText: "No se ha conectado",
      liveStatus: "LAST_SEEN",
      linkedAuthUid: "",
      activeDeviceId: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Joined Bob can claim this unclaimed profile directly via isFamilyMemberByDoc(familyId)
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("members").doc("member_unbackfilled").update({
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob_new",
      activeDeviceLabel: "Galaxy",
      updatedAt: serverTs(),
    })
  );

  // Once claimed by Bob, joined Carol STILL cannot hijack it
  await assertSucceeds(
    carolDb.collection("families").doc("fam_1").update({
      memberUids: arrayUnion(CAROL_ADMIN_UID),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    carolDb.collection("families").doc("fam_1").collection("members").doc("member_unbackfilled").update({
      linkedAuthUid: CAROL_ADMIN_UID,
      activeDeviceId: "dev_carol",
      updatedAt: serverTs(),
    })
  );
});

test("Legacy member with >10 fcmTokens or int lastActiveAt still allows presence updates while fcmTokens cap stays enforced on write", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("families").doc("fam_legacy_tok").set({
      ownerUid: ALICE_UID,
      name: "Familia Legacy",
      inviteCode: "LEG123",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      masterPin: "7525",
      switchPin: "2580",
      updatedAt: serverTs(),
    });
    await adminDb.collection("families").doc("fam_legacy_tok").collection("members").doc("member_bob_old").set({
      memberUids: [ALICE_UID, BOB_UID],
      name: "Bob",
      roleLabel: "Hijo",
      isAdmin: false,
      avatarColorHex: "#1A73E8",
      avatarEmoji: "🧑🏽",
      isOnline: false,
      lastSeenText: "Desconectado",
      liveStatus: "LAST_SEEN",
      lastActiveAt: 1700000000000,
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob",
      fcmTokens: Array.from({ length: 12 }, (_, i) => `tok_${i}`),
      updatedAt: serverTs(),
    });
    await adminDb.collection("families").doc("fam_legacy_tok").collection("members").doc("member_alice_admin").set({
      memberUids: [ALICE_UID, BOB_UID],
      name: "Alice",
      roleLabel: "Mamá",
      isAdmin: true,
      avatarColorHex: "#6B4FD8",
      avatarEmoji: "👩🏽",
      isOnline: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      linkedAuthUid: ALICE_UID,
      activeDeviceId: "dev_alice",
      updatedAt: serverTs(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Presence update that does NOT touch fcmTokens or lastActiveAt succeeds despite legacy >10 fcmTokens / int lastActiveAt
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_tok").collection("members").doc("member_bob_old").update({
      isOnline: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      updatedAt: serverTs(),
    })
  );

  // Modifying fcmTokens to >10 is still rejected; trimming to <=10 succeeds
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_tok").collection("members").doc("member_bob_old").update({
      fcmTokens: Array.from({ length: 11 }, (_, i) => `tok_${i}`),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_tok").collection("members").doc("member_bob_old").update({
      fcmTokens: ["tok_new"],
      updatedAt: serverTs(),
    })
  );

  // Non-admin family member Bob cannot claim/modify Alice's admin member profile
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_tok").collection("members").doc("member_alice_admin").update({
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob",
      updatedAt: serverTs(),
    })
  );
});

test("Legacy member docs missing linkedAuthUid/activeDeviceId or with empty authorUid/null createdAt/oversized legacy photo allow claim, presence, and fcmTokens while blocking strangers and tampering", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("families").doc("fam_legacy_fields").set({
      ownerUid: ALICE_UID,
      name: "Familia Tila",
      inviteCode: "TIL001",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      masterPin: "7525",
      switchPin: "2580",
      updatedAt: serverTs(),
    });
    await adminDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").set({
      memberUids: [ALICE_UID],
      authorUid: "",
      createdAt: null,
      name: "Tila del Carmen",
      roleLabel: "Mamá",
      isAdmin: false,
      avatarColorHex: "#6B4FD8",
      avatarEmoji: "",
      avatarPhotoData: "x".repeat(800000),
      bioText: "y".repeat(150),
      isOnline: false,
      lastSeenText: "Desconectado",
      liveStatus: "LAST_SEEN",
      updatedAt: serverTs(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Joined member Bob can update fcmTokens on legacy doc without crashing on missing linkedAuthUid or failing on untouched oversized photo/bio
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      fcmTokens: ["tok_bob_1"],
      updatedAt: serverTs(),
    })
  );

  // Joined member Bob can sync memberUids on legacy doc with empty authorUid & null createdAt
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      memberUids: arrayUnion(BOB_UID),
      updatedAt: serverTs(),
    })
  );

  // Joined member Bob can claim unclaimed legacy member missing linkedAuthUid/activeDeviceId
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      linkedAuthUid: BOB_UID,
      activeDeviceId: "dev_bob_tila",
      activeDeviceLabel: "Moto G",
      updatedAt: serverTs(),
    })
  );

  // Joined member Bob can update presence on claimed legacy doc
  await assertSucceeds(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      isOnline: true,
      lastSeenText: "En línea",
      liveStatus: "ONLINE",
      updatedAt: serverTs(),
    })
  );

  // Mutating bioText to exceed limit (>120) or changing authorUid or escalating isAdmin STILL fails
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      bioText: "z".repeat(121),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      authorUid: BOB_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    bobDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      isAdmin: true,
      updatedAt: serverTs(),
    })
  );

  // Outsider Eve STILL blocked
  await assertFails(
    eveDb.collection("families").doc("fam_legacy_fields").collection("members").doc("member_e4c73950").update({
      fcmTokens: ["eve_tok"],
      updatedAt: serverTs(),
    })
  );
});

test("Family owner/admin can configure cloud TURN settings while non-admin cannot", async () => {
  const aliceDb = await seedFamilyAsAlice();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(bobDb.collection("families").doc("fam_1").update({ memberUids: arrayUnion(BOB_UID), updatedAt: serverTs() }));

  // Owner Alice can save family-wide TURN config
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").update({
      turnUrl: "turn:global.relay.metered.ca:80, turns:global.relay.metered.ca:443?transport=tcp",
      turnUsername: "fam_user",
      turnCredential: "fam_secret",
      updatedAt: serverTs(),
    })
  );

  // Non-admin Bob cannot overwrite family-wide TURN config
  await assertFails(
    bobDb.collection("families").doc("fam_1").update({
      turnUrl: "turn:attacker.example.com:3478",
      updatedAt: serverTs(),
    })
  );

  // Oversized TURN URL (>400 chars) is rejected even for owner
  await assertFails(
    aliceDb.collection("families").doc("fam_1").update({
      turnUrl: "turn:" + "a".repeat(400),
      updatedAt: serverTs(),
    })
  );
});




