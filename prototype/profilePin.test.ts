import assert from "node:assert/strict";
import {test} from "node:test";
import {createPin, verifyPin} from "./profilePin.ts";
import {activeProfile, createProfile, decodeProfiles, encodeProfiles, exportBackup, importBackup, initialProfiles,
  selectProfile, setProfilePin, updateProfile} from "./profiles.ts";

test("demande le code existant pour sélectionner, remplacer ou retirer le PIN", async () => {
  const pin = await createPin("0123", new Uint8Array(16));
  assert.equal(pin.hash, "9e3528176c80b370db7570f0da775cbf03f4b5f44e5faa8c785501b41e367735");
  assert.equal(await verifyPin(pin,"9999"), false);
  assert.equal(await verifyPin(pin,"0123"), true);
  await assert.rejects(createPin("abcd",new Uint8Array(16)));
  const store = createProfile(initialProfiles(),"Alice");
  const id = store.activeId;
  const locked = await setProfilePin(store,id,"",pin);
  const reopened = decodeProfiles(encodeProfiles(locked));
  assert.throws(()=>decodeProfiles(encodeProfiles(locked).replace(pin.hash,"corrupt")));
  const family = await selectProfile(reopened,"default");
  await assert.rejects(selectProfile(family,id,"9999"));
  assert.equal((await selectProfile(family,id,"0123")).activeId,id);
  await assert.rejects(setProfilePin(locked,id,"9999",undefined));
  await assert.rejects(setProfilePin(locked,id,"9999",pin));
  assert.equal(activeProfile(await setProfilePin(locked,id,"0123",undefined)).pin,undefined);
  const json = exportBackup(activeProfile(locked));
  assert.doesNotMatch(json,/pin|hash|salt/i);
  const restored = updateProfile(locked,id,importBackup(json));
  assert.deepEqual(activeProfile(restored).pin,pin);
});
