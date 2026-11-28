import {File, Paths} from "expo-file-system";
import {Platform, Settings} from "react-native";
import {Language, storedLanguage} from "./presentation";

const key="cineligia-interface-language";

export function readLanguage():Language {
  try {
    if(Platform.OS==="ios")return storedLanguage(Settings.get(key));
    const file=new File(Paths.document,key);
    return storedLanguage(file.exists?file.textSync():undefined);
  }catch{return "fr";}
}

export function saveLanguage(value:Language) {
  if(Platform.OS==="ios")Settings.set({[key]:value});
  else new File(Paths.document,key).write(value);
}
