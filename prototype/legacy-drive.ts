export async function driveProbe(token: string) {
  const url = new URL("https://www.googleapis.com/drive/v3/files");
  url.searchParams.set("q", `trashed=false and appProperties has { key='cinechoixBackup' and value='1' }`);
  url.searchParams.set("fields", "files(id),nextPageToken");
  const response = await fetch(url.toString(), {headers: {Authorization: `Bearer ${token}`}});
  if (!response.ok) throw new Error(`Drive · HTTP ${response.status}`);
  const result = await response.json();
  return result.files?.length ?? 0;
}

export async function driveDeviceCode(clientId: string) {
  if (!/^[0-9]+-[\w-]+\.apps\.googleusercontent\.com$/.test(clientId)) throw new Error("ID client OAuth Google attendu");
  const response = await fetch("https://oauth2.googleapis.com/device/code", {
    method:"POST", headers:{"Content-Type":"application/x-www-form-urlencoded"},
    signal:AbortSignal.timeout(15000), redirect:"error",
    body:new URLSearchParams({client_id:clientId,scope:"https://www.googleapis.com/auth/drive.file"}).toString()
  });
  if (!response.ok) throw new Error(`Google OAuth · HTTP ${response.status}`);
  const result = await response.json();
  const url = new URL(String(result.verification_url));
  if (url.protocol!=="https:" || !["google.com","www.google.com","accounts.google.com"].includes(url.hostname))
    throw new Error("Adresse Google inattendue");
  return {url:url.toString(),userCode:String(result.user_code),deviceCode:String(result.device_code),
    interval:Number(result.interval)||5,expiresIn:Number(result.expires_in)};
}
