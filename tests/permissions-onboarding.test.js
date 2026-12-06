const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const read = p => fs.readFileSync(path.join(__dirname, "..", p), "utf8");

test("native notification permission is requested once after Google sign-in, not on cold launch", () => {
  const app = read("app.js");
  assert.match(app, /requestPostLoginPermissions\(\)/);
  assert.match(app, /rb_notification_prompt_after_login_v1/);
  assert.match(app, /P\.enable\(\)/);
  assert.match(app, /SIGNED_IN.*completeGoogleSignIn/);
  assert.match(app, /completeGoogleSignIn\(\)[\s\S]{0,150}requestPostLoginPermissions/);
});

test("camera and microphone permissions are requested only when a call is started or answered", () => {
  const app = read("app.js");
  const media = read("android/app/src/main/java/com/registerbook/community/MediaPermissionsPlugin.java");
  const main = read("android/app/src/main/java/com/registerbook/community/MainActivity.java");
  const manifest = read("android/app/src/main/AndroidManifest.xml");
  assert.match(app, /requestForCall\(\{ video: kind === "video" \}\)/);
  assert.match(app, /await requestCallPermissions\(callKind\)/);
  assert.match(app, /await requestCallPermissions\(\(state\.call && state\.call\.kind\) \|\| "audio"\)/);
  assert.match(media, /@Permission\(alias = "microphone"/);
  assert.match(media, /@Permission\(alias = "camera"/);
  assert.match(media, /requestPermissionForAlias\("microphone"/);
  assert.match(media, /requestPermissionForAlias\("camera"/);
  assert.match(main, /registerPlugin\(MediaPermissionsPlugin\.class\)/);
  assert.match(manifest, /android\.permission\.RECORD_AUDIO/);
  assert.match(manifest, /android\.permission\.CAMERA/);
});

test("Quick access pins up to five registers per signed-in user", () => {
  const app = read("app.js");
  assert.match(app, /rb_pinned_registers_/);
  assert.match(app, /ids\.length >= 5/);
  assert.match(app, /Quick access/);
  assert.match(app, /togglePinnedRegister/);
});
