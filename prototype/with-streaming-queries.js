const {withAndroidManifest} = require("expo/config-plugins");
module.exports = config => withAndroidManifest(config, config => {
  const manifest = config.modResults.manifest;
  manifest.queries ??= [];
  manifest.queries.push({package: ["com.netflix.ninja", "com.netflix.mediaclient"].map(name => ({
    $: {"android:name": name}
  }))});
  return config;
});
