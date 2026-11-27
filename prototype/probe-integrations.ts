import {readFile} from "node:fs/promises";
import {setTimeout as delay} from "node:timers/promises";
import {details, discoverRoute, driveDeviceCode, type Film, readBackup, restoreBackup, tmdb} from "./model.ts";

const [kind, path, backupPath]=process.argv.slice(2);
if(!path)throw new Error("Usage : node probe-integrations.ts tmdb|drive|backup fichier-local [sauvegarde]");
const contents=await readFile(path,"utf8");
if(kind==="backup"){
  console.log(readBackup(contents));
}else if(kind==="tmdb"){
  const restored=backupPath?restoreBackup(await readFile(backupPath,"utf8")):undefined;
  const token=contents.trim().replace(/^Bearer\s+/i,"");
  const response=await tmdb(token,discoverRoute(restored),AbortSignal.timeout(15000));
  const result=(response.results as Film[]).find(movie=>!restored?.excluded.has(movie.id));
  if(!result)throw new Error("Aucun film admissible dans la première page");
  const film=await details(token,result,AbortSignal.timeout(15000));
  console.log("TMDB authentifié ·",response.results.length,"résultats · fiche détaillée · bande-annonce référencée :",Boolean(film.trailer));
}else if(kind==="drive"){
  const json=JSON.parse(contents);const client=json.installed??json;
  const code=await driveDeviceCode(client.client_id);
  const deadline=Date.now()+Math.min(code.expiresIn,900)*1000;
  console.log(`Ouvrir ${code.url} et saisir ${code.userCode}`);
  let interval=code.interval;
  let access:string|undefined;
  while(Date.now()<deadline && !access){
    await delay(interval*1000);
    const response=await fetch("https://oauth2.googleapis.com/token",{
      method:"POST",headers:{"Content-Type":"application/x-www-form-urlencoded"},signal:AbortSignal.timeout(15000),
      body:new URLSearchParams({client_id:client.client_id,client_secret:client.client_secret,device_code:code.deviceCode,
        grant_type:"urn:ietf:params:oauth:grant-type:device_code"})
    });
    const data=await response.json();
    if(response.ok && typeof data.access_token==="string"){access=data.access_token;break;}
    if(data.error==="slow_down"){interval+=5;continue;}
    if(data.error!=="authorization_pending")throw new Error(`Google OAuth · HTTP ${response.status} · ${data.error??"erreur"}`);
  }
  if(!access)throw new Error("Consentement Google expiré");
  const url=new URL("https://www.googleapis.com/drive/v3/files");
  url.searchParams.set("q",`trashed=false and appProperties has { key='cinechoixBackup' and value='1' }`);
  url.searchParams.set("fields","files(id,size),nextPageToken");
  url.searchParams.set("pageSize","1");
  url.searchParams.set("orderBy","createdTime desc");
  const opts={headers:{Authorization:`Bearer ${access}`},signal:AbortSignal.timeout(15000)};
  const listing=await fetch(url,opts);
  if(!listing.ok)throw new Error(`Drive · HTTP ${listing.status}`);
  const files=(await listing.json()).files;
  console.log("Consentement OAuth et liste Drive validés");
  if(files?.[0]){
    if(Number(files[0].size)>2*1024*1024)throw new Error("Sauvegarde Drive trop volumineuse");
    const read=await fetch(`https://www.googleapis.com/drive/v3/files/${encodeURIComponent(files[0].id)}?alt=media`,opts);
    if(!read.ok)throw new Error(`Téléchargement Drive · HTTP ${read.status}`);
    const backup=await read.text();
    console.log("Sauvegarde Drive lue et paramètres convertis",readBackup(backup));
    console.log("Jeton TMDB présent :",Boolean(restoreBackup(backup).token));
  }else console.log("Aucune sauvegarde visible avec ce client");
}else throw new Error("Sonde inconnue");
