import {pbkdf2Async} from "@noble/hashes/pbkdf2";
import {sha256} from "@noble/hashes/sha256";
import {bytesToHex, hexToBytes} from "@noble/hashes/utils";

export type ProfilePin = {salt: string; hash: string};
export const validPin = (pin: string) => /^[0-9]{4}$/.test(pin);

async function pinHash(pin: string, salt: Uint8Array) {
  return pbkdf2Async(sha256,Uint8Array.from(pin,digit=>digit.charCodeAt(0)),salt,{c:120_000,dkLen:32});
}

export async function createPin(pin: string, salt: Uint8Array): Promise<ProfilePin> {
  if (!validPin(pin) || salt.length !== 16) throw new Error("PIN invalide.");
  return {salt:bytesToHex(salt),hash:bytesToHex(await pinHash(pin,salt))};
}

export async function verifyPin(record: ProfilePin, pin: string) {
  if (!validPin(pin)) return false;
  const expected = hexToBytes(record.hash);
  const actual = await pinHash(pin,hexToBytes(record.salt));
  let difference = 0;
  for (let index=0; index<expected.length; index++) difference |= expected[index] ^ actual[index];
  return difference === 0;
}
